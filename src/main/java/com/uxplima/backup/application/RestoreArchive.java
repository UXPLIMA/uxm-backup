package com.uxplima.backup.application;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import com.uxplima.backup.application.port.Archives;
import com.uxplima.backup.application.port.AuditLog;
import com.uxplima.backup.application.port.BackupStorage;
import com.uxplima.backup.application.port.Disk;
import com.uxplima.backup.application.port.LocalFiles;
import com.uxplima.backup.application.port.ServerFacts;
import com.uxplima.backup.application.port.Storages;
import com.uxplima.backup.application.port.VerifyReport;
import com.uxplima.backup.domain.BackupId;
import com.uxplima.backup.domain.Manifest;
import com.uxplima.backup.domain.RestoreItem;
import org.jspecify.annotations.Nullable;

public final class RestoreArchive {

    public record Actor(String name, boolean console, String from) {

        public Actor {
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(from, "from");
        }
    }

    public record Limits(long freeSpaceFloorBytes, Duration tokenLife, String databaseFolder) {

        public Limits {
            Objects.requireNonNull(tokenLife, "tokenLife");
            Objects.requireNonNull(databaseFolder, "databaseFolder");
        }
    }

    public record Plan(BackupId id, String token, Instant expiresAt, List<RestoreItem> items, long bytes) {

        public Plan {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(token, "token");
            Objects.requireNonNull(expiresAt, "expiresAt");
            items = List.copyOf(Objects.requireNonNull(items, "items"));
        }
    }

    public enum Refusal {
        NOT_CONSOLE,
        PLAYERS_ONLINE,
        NO_PASSPHRASE,
        WRONG_PASSPHRASE,
        NO_PLAN,
        WRONG_TOKEN,
        PLAN_EXPIRED,
        NOT_FOUND,
        DAMAGED,
        NO_ROOM,
        BUSY,
        FAILED
    }

    public sealed interface Outcome {

        record Refused(Refusal why, String detail) implements Outcome {}

        record Planned(Plan plan) implements Outcome {}

        record Extracted(BackupId id, Path target) implements Outcome {}

        record Restored(BackupId id, List<RestoreItem> items, List<String> asides) implements Outcome {}
    }

    private static final DateTimeFormatter ASIDE_STAMP =
            DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss", Locale.ROOT).withZone(ZoneOffset.UTC);

    private final Archives archives;
    private final Storages storages;
    private final ServerFacts server;
    private final Disk disk;
    private final LocalFiles files;
    private final AuditLog audit;
    private final RunLock lock;
    private final Clock clock;
    private final Path workDirectory;
    private final Supplier<Limits> limits;
    private final Supplier<Passphrase> passphrase;
    private final AtomicReference<@Nullable Plan> pending = new AtomicReference<>();

    public RestoreArchive(
            Archives archives,
            Storages storages,
            ServerFacts server,
            Disk disk,
            LocalFiles files,
            AuditLog audit,
            RunLock lock,
            Clock clock,
            Path workDirectory,
            Supplier<Limits> limits,
            Supplier<Passphrase> passphrase) {
        this.archives = Objects.requireNonNull(archives, "archives");
        this.storages = Objects.requireNonNull(storages, "storages");
        this.server = Objects.requireNonNull(server, "server");
        this.disk = Objects.requireNonNull(disk, "disk");
        this.files = Objects.requireNonNull(files, "files");
        this.audit = Objects.requireNonNull(audit, "audit");
        this.lock = Objects.requireNonNull(lock, "lock");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.workDirectory = Objects.requireNonNull(workDirectory, "workDirectory");
        this.limits = Objects.requireNonNull(limits, "limits");
        this.passphrase = Objects.requireNonNull(passphrase, "passphrase");
    }

    public Outcome extractTo(BackupId id, Path target, Actor actor) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(actor, "actor");
        if (!actor.console()) {
            return new Outcome.Refused(Refusal.NOT_CONSOLE, "");
        }
        Optional<BackupId> busy = lock.take(id);
        if (busy.isPresent()) {
            return new Outcome.Refused(Refusal.BUSY, busy.get().value());
        }
        try {
            Optional<Path> local = fetch(id);
            if (local.isEmpty()) {
                return new Outcome.Refused(Refusal.NOT_FOUND, id.value());
            }
            try {
                archives.extract(local.get(), target);
                audit.wrote(line(actor, id, "extracted to " + target));
                return new Outcome.Extracted(id, target);
            } finally {
                removeQuietly(local.get());
            }
        } catch (Exception cannotExtract) {
            return new Outcome.Refused(Refusal.FAILED, String.valueOf(cannotExtract.getMessage()));
        } finally {
            lock.release(id);
        }
    }

    public Outcome plan(BackupId id, Actor actor) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(actor, "actor");
        Optional<Outcome.Refused> stopped = guards(actor);
        if (stopped.isPresent()) {
            return stopped.get();
        }
        try {
            Optional<Path> local = fetch(id);
            if (local.isEmpty()) {
                return new Outcome.Refused(Refusal.NOT_FOUND, id.value());
            }
            try {
                Manifest manifest = archives.manifestOf(local.get());
                List<RestoreItem> items = RestoreItem.of(manifest, limits.get().databaseFolder());
                Plan plan = new Plan(
                        id, newToken(), clock.instant().plus(limits.get().tokenLife()), items, manifest.totalBytes());
                pending.set(plan);
                audit.wrote(line(actor, id, "planned a restore of " + items.size() + " items"));
                return new Outcome.Planned(plan);
            } finally {
                removeQuietly(local.get());
            }
        } catch (Exception cannotRead) {
            return new Outcome.Refused(Refusal.FAILED, String.valueOf(cannotRead.getMessage()));
        }
    }

    public Outcome commit(BackupId id, String token, String plainPassphrase, Actor actor) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(token, "token");
        Objects.requireNonNull(plainPassphrase, "plainPassphrase");
        Objects.requireNonNull(actor, "actor");

        Optional<Outcome.Refused> stopped = guards(actor);
        if (stopped.isPresent()) {
            return stopped.get();
        }
        if (!passphrase.get().matches(plainPassphrase)) {
            audit.wrote(line(actor, id, "gave the wrong passphrase"));
            return new Outcome.Refused(Refusal.WRONG_PASSPHRASE, "");
        }
        Plan plan = pending.get();
        if (plan == null) {
            return new Outcome.Refused(Refusal.NO_PLAN, "");
        }
        if (!plan.id().equals(id) || !constantTimeEquals(plan.token(), token)) {
            return new Outcome.Refused(Refusal.WRONG_TOKEN, "");
        }
        if (clock.instant().isAfter(plan.expiresAt())) {
            pending.set(null);
            return new Outcome.Refused(Refusal.PLAN_EXPIRED, "");
        }

        long floor = limits.get().freeSpaceFloorBytes();
        long usable = disk.usableBytes(server.serverDirectory());
        if (usable - plan.bytes() < floor) {
            return new Outcome.Refused(
                    Refusal.NO_ROOM, usable + " usable, " + plan.bytes() + " needed, floor " + floor);
        }

        Optional<BackupId> busy = lock.take(id);
        if (busy.isPresent()) {
            return new Outcome.Refused(Refusal.BUSY, busy.get().value());
        }
        try {
            return apply(plan, actor);
        } catch (Exception failed) {
            audit.wrote(line(actor, id, "failed: " + failed.getMessage()));
            return new Outcome.Refused(Refusal.FAILED, String.valueOf(failed.getMessage()));
        } finally {
            lock.release(id);
            pending.set(null);
        }
    }

    private Outcome apply(Plan plan, Actor actor) throws Exception {
        Optional<Path> local = fetch(plan.id());
        if (local.isEmpty()) {
            return new Outcome.Refused(Refusal.NOT_FOUND, plan.id().value());
        }
        VerifyReport report = archives.verify(local.get());
        if (!report.isWhole()) {
            removeQuietly(local.get());
            return new Outcome.Refused(
                    Refusal.DAMAGED,
                    report.missing().size() + " missing, " + report.damaged().size() + " damaged");
        }

        Path staged = workDirectory.resolve("restore").resolve(plan.id().value());
        List<String> asides = new ArrayList<>();
        try {
            archives.extract(local.get(), staged);
            String stamp = ASIDE_STAMP.format(clock.instant());
            for (RestoreItem item : plan.items()) {
                Path from = staged.resolve(item.archivePrefix());
                if (!files.exists(from)) {
                    continue;
                }
                Path to = server.serverDirectory().resolve(item.target());
                if (files.exists(to)) {
                    Path aside = to.resolveSibling(to.getFileName() + ".replaced-" + stamp);
                    files.moveAside(to, aside);
                    asides.add(aside.getFileName().toString());
                }
                files.moveInto(from, to);
                audit.wrote(line(actor, plan.id(), "restored " + item.target() + " (" + item.bytes() + " bytes)"));
            }
            return new Outcome.Restored(plan.id(), plan.items(), List.copyOf(asides));
        } finally {
            removeQuietly(staged);
            removeQuietly(local.get());
        }
    }

    private Optional<Outcome.Refused> guards(Actor actor) {
        if (!actor.console()) {
            return Optional.of(new Outcome.Refused(Refusal.NOT_CONSOLE, ""));
        }
        if (server.onlinePlayers() > 0) {
            return Optional.of(new Outcome.Refused(Refusal.PLAYERS_ONLINE, String.valueOf(server.onlinePlayers())));
        }
        if (!passphrase.get().isSet()) {
            return Optional.of(new Outcome.Refused(Refusal.NO_PASSPHRASE, ""));
        }
        return Optional.empty();
    }

    private Optional<Path> fetch(BackupId id) throws Exception {
        Path local = workDirectory.resolve("restore").resolve(id.fileName());
        for (BackupStorage storage : storages.all()) {
            Optional<Path> fetched = storage.fetch(id, local);
            if (fetched.isPresent()) {
                return fetched;
            }
        }
        return Optional.empty();
    }

    private String newToken() {
        byte[] bytes = new byte[6];
        new SecureRandom().nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    private static boolean constantTimeEquals(String left, String right) {
        return MessageDigest.isEqual(left.getBytes(StandardCharsets.UTF_8), right.getBytes(StandardCharsets.UTF_8));
    }

    private String line(Actor actor, BackupId id, String what) {
        return clock.instant() + " " + actor.name() + " from " + actor.from() + " " + what + " [" + id + "]";
    }

    private void removeQuietly(Path path) {
        try {
            files.removeWorkTree(path);
        } catch (Exception cannotRemove) {
            // ignored
        }
    }
}
