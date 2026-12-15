package com.uxplima.backup.application;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

import com.uxplima.backup.application.port.ArchiveWriter;
import com.uxplima.backup.application.port.Archives;
import com.uxplima.backup.application.port.BackupStorage;
import com.uxplima.backup.application.port.DatabaseDumps;
import com.uxplima.backup.application.port.Disk;
import com.uxplima.backup.application.port.Participants;
import com.uxplima.backup.application.port.Progress;
import com.uxplima.backup.application.port.RunHistory;
import com.uxplima.backup.application.port.RunMoments;
import com.uxplima.backup.application.port.ServerFacts;
import com.uxplima.backup.application.port.Storages;
import com.uxplima.backup.application.port.WorldControl;
import com.uxplima.backup.domain.BackupId;
import com.uxplima.backup.domain.BackupSet;
import com.uxplima.backup.domain.Excludes;
import com.uxplima.backup.domain.Manifest;
import com.uxplima.backup.domain.ManifestHeader;
import com.uxplima.backup.domain.RunRecord;
import com.uxplima.backup.domain.RunState;
import com.uxplima.backup.domain.SourceSpec;
import com.uxplima.backup.domain.StorageId;

public final class RunBackup {

    public record Limits(long freeSpaceFloorBytes, Duration participantTimeout) {

        public Limits {
            Objects.requireNonNull(participantTimeout, "participantTimeout");
            if (freeSpaceFloorBytes < 0) {
                throw new IllegalArgumentException("the free space floor cannot be negative: " + freeSpaceFloorBytes);
            }
        }
    }

    private final Archives archives;
    private final Disk disk;
    private final WorldControl worlds;
    private final ServerFacts server;
    private final DatabaseDumps databases;
    private final Storages storages;
    private final Participants participants;
    private final RunHistory history;
    private final Progress progress;
    private final RunLock lock;
    private final RunMoments moments;
    private final Clock clock;
    private final Path workDirectory;
    private final Supplier<List<Path>> ownOutput;
    private final Supplier<Limits> limits;

    public RunBackup(
            Archives archives,
            Disk disk,
            WorldControl worlds,
            ServerFacts server,
            DatabaseDumps databases,
            Storages storages,
            Participants participants,
            RunHistory history,
            Progress progress,
            RunLock lock,
            Clock clock,
            Path workDirectory,
            Supplier<List<Path>> ownOutput,
            Supplier<Limits> limits,
            RunMoments moments) {
        this.archives = Objects.requireNonNull(archives, "archives");
        this.disk = Objects.requireNonNull(disk, "disk");
        this.worlds = Objects.requireNonNull(worlds, "worlds");
        this.server = Objects.requireNonNull(server, "server");
        this.databases = Objects.requireNonNull(databases, "databases");
        this.storages = Objects.requireNonNull(storages, "storages");
        this.participants = Objects.requireNonNull(participants, "participants");
        this.history = Objects.requireNonNull(history, "history");
        this.progress = Objects.requireNonNull(progress, "progress");
        this.lock = Objects.requireNonNull(lock, "lock");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.workDirectory = Objects.requireNonNull(workDirectory, "workDirectory");
        this.ownOutput = Objects.requireNonNull(ownOutput, "ownOutput");
        this.limits = Objects.requireNonNull(limits, "limits");
        this.moments = Objects.requireNonNull(moments, "moments");
    }

    public RunRecord run(BackupSet set) {
        Objects.requireNonNull(set, "set");

        Instant startedAt = clock.instant();
        BackupId id = BackupId.of(set.name(), startedAt);

        Optional<BackupId> busy = lock.take(id);
        if (busy.isPresent()) {
            return refused(id, set, startedAt, "another run is in flight: " + busy.get());
        }
        try {
            return guarded(id, set, startedAt);
        } finally {
            lock.release(id);
        }
    }

    private RunRecord guarded(BackupId id, BackupSet set, Instant startedAt) {
        long estimate = estimateBytes(set);
        long floor = limits.get().freeSpaceFloorBytes();
        long usable = disk.usableBytes(workDirectory);
        if (usable - estimate < floor) {
            return refused(
                    id,
                    set,
                    startedAt,
                    "the disk would drop below the floor: " + usable + " usable, about " + estimate + " needed, floor "
                            + floor);
        }

        RunRecord running = RunRecord.started(id, set.name(), startedAt);
        history.save(running);
        progress.started(id, estimate);
        moments.started(running);

        Path archive = workDirectory.resolve(id.fileName());
        try {
            Manifest manifest = write(id, set, archive);
            List<StorageId> reached = deliver(archive, id, set);
            Instant endedAt = clock.instant();
            RunState state = reached.size() == set.storages().size() ? RunState.DONE : RunState.PARTIAL;
            RunRecord done =
                    new RunRecord(id, set.name(), startedAt, endedAt, state, manifest.totalBytes(), reached, null);
            history.save(done);
            progress.finished(id, true, state.name());
            moments.finished(done);
            return done;
        } catch (Exception failed) {
            RunRecord broken = new RunRecord(
                    id,
                    set.name(),
                    startedAt,
                    clock.instant(),
                    RunState.FAILED,
                    0L,
                    List.of(),
                    String.valueOf(failed.getMessage()));
            history.save(broken);
            progress.finished(id, false, String.valueOf(failed.getMessage()));
            moments.finished(broken);
            return broken;
        } finally {
            deleteQuietly(id, archive);
        }
    }

    private Manifest write(BackupId id, BackupSet set, Path archive) throws Exception {
        Files.createDirectories(workDirectory);
        participants.prepare(limits.get().participantTimeout());

        try (ArchiveWriter writer = archives.create(archive)) {
            List<String> worldNames = set.worlds();
            if (!worldNames.isEmpty()) {
                worlds.heldStill(worldNames, () -> copyWorlds(writer, set, id));
            }
            for (SourceSpec source : set.sources()) {
                if (source instanceof SourceSpec.Files files) {
                    Path root = server.serverDirectory().resolve(files.path());
                    writer.addTree("files/" + files.path(), root, guarded(set, "files/" + files.path(), root));
                    progress.advanced(id, writer.bytesWritten());
                }
                if (source instanceof SourceSpec.Database database) {
                    Path dump = databases.dump(database, workDirectory);
                    try {
                        writer.add("databases/" + dump.getFileName(), dump);
                    } finally {
                        deleteQuietly(id, dump);
                    }
                    progress.advanced(id, writer.bytesWritten());
                }
            }
            return writer.finish(header(id, set));
        }
    }

    private void copyWorlds(ArchiveWriter writer, BackupSet set, BackupId id) throws Exception {
        for (SourceSpec source : set.sources()) {
            if (source instanceof SourceSpec.World world) {
                Path root = server.worldFolder(world.name());
                writer.addTree("worlds/" + world.name(), root, guarded(set, "worlds/" + world.name(), root));
                progress.advanced(id, writer.bytesWritten());
            }
        }
    }

    private ManifestHeader header(BackupId id, BackupSet set) {
        return new ManifestHeader(
                id,
                set.name(),
                clock.instant(),
                server.version(),
                server.platform(),
                server.plugins(),
                set.sources().stream().map(SourceSpec::label).toList());
    }

    private List<StorageId> deliver(Path archive, BackupId id, BackupSet set) {
        List<StorageId> reached = new ArrayList<>();
        for (StorageId wanted : set.storages()) {
            Optional<BackupStorage> storage = storages.byId(wanted);
            if (storage.isEmpty()) {
                progress.finished(id, false, "the set names a storage that is off or missing: " + wanted);
                continue;
            }
            try {
                storage.get().put(archive, id);
                reached.add(wanted);
            } catch (Exception uploadFailed) {
                progress.finished(id, false, wanted + ": " + uploadFailed.getMessage());
            }
        }
        return List.copyOf(reached);
    }

    private long estimateBytes(BackupSet set) {
        for (RunRecord past : history.recent(50)) {
            if (past.set().equals(set.name()) && past.state() == RunState.DONE && past.bytes() > 0) {
                return past.bytes();
            }
        }
        long total = 0L;
        for (SourceSpec source : set.sources()) {
            if (source instanceof SourceSpec.World world) {
                Path root = server.worldFolder(world.name());
                total += disk.sizeOf(root, guarded(set, "worlds/" + world.name(), root));
            }
            if (source instanceof SourceSpec.Files files) {
                Path root = server.serverDirectory().resolve(files.path());
                total += disk.sizeOf(root, guarded(set, "files/" + files.path(), root));
            }
        }
        return total;
    }

    private Excludes guarded(BackupSet set, String prefix, Path root) {
        Path top = root.toAbsolutePath().normalize();
        List<String> globs = new ArrayList<>();
        for (Path output : ownOutput.get()) {
            Path guardedPath = output.toAbsolutePath().normalize();
            if (!guardedPath.startsWith(top)) {
                continue;
            }
            String relative = top.relativize(guardedPath).toString().replace(File.separatorChar, '/');
            globs.add(relative.isEmpty() ? prefix : prefix + "/" + relative);
        }
        return globs.isEmpty() ? set.excludes() : set.excludes().and(Excludes.of(globs));
    }

    private RunRecord refused(BackupId id, BackupSet set, Instant startedAt, String why) {
        RunRecord record =
                new RunRecord(id, set.name(), startedAt, clock.instant(), RunState.REFUSED, 0L, List.of(), why);
        history.save(record);
        progress.finished(id, false, why);
        moments.finished(record);
        return record;
    }

    private void deleteQuietly(BackupId id, Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (Exception cannotDelete) {
            progress.finished(id, false, "the work file stayed behind: " + cannotDelete.getMessage());
        }
    }
}
