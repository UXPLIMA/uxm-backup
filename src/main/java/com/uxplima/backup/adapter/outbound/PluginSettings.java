package com.uxplima.backup.adapter.outbound;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import com.uxplima.backup.adapter.outbound.storage.StorageSettings;
import com.uxplima.backup.application.RestoreArchive;
import com.uxplima.backup.application.RunBackup;
import com.uxplima.backup.domain.BackupSet;
import com.uxplima.backup.domain.Excludes;
import com.uxplima.backup.domain.Retention;
import com.uxplima.backup.domain.Schedule;
import com.uxplima.backup.domain.SetName;
import com.uxplima.backup.domain.SourceSpec;
import com.uxplima.backup.domain.StorageId;
import com.uxplima.uxmlib.config.HoconConfig;
import com.uxplima.uxmlib.text.language.LanguageSettings;
import org.jspecify.annotations.Nullable;
import org.spongepowered.configurate.ConfigurationNode;

public final class PluginSettings {

    private static final String[] OPERATOR_LISTS = {"sets", "storages"};

    public static boolean bringUpToDate(Path file, ClassLoader resources) {
        Objects.requireNonNull(file, "file");
        Objects.requireNonNull(resources, "resources");
        if (!Files.isRegularFile(file)) {
            return false;
        }
        HoconConfig config = HoconConfig.load(file);
        boolean moved = renamed(config, "moments", "effects");
        boolean added = config.mergeDefaults("config.conf", resources, OPERATOR_LISTS);
        if (moved && !added) {
            config.save();
        }
        return moved || added;
    }

    static boolean renamed(HoconConfig config, String from, String to) {
        ConfigurationNode old = config.nodeAt((Object[]) from.split("\\."));
        ConfigurationNode now = config.nodeAt((Object[]) to.split("\\."));
        if (old.virtual() || !now.virtual()) {
            return false;
        }
        now.from(old);
        Objects.requireNonNull(old.parent(), "parent").removeChild(old.key());
        return true;
    }

    public record Snapshot(
            LanguageSettings language,
            com.uxplima.uxmlib.storage.sql.StorageSettings storage,
            String workFolder,
            int compressionLevel,
            Duration participantTimeout,
            Duration progressInterval,
            long freeSpaceFloorBytes,
            boolean externalDumpsAllowed,
            int externalDumpTimeoutSeconds,
            Excludes globalExcludes,
            List<BackupSet> sets,
            List<StorageSettings> storages,
            Restore restore,
            Shutdown shutdown,
            DiscordNotifier.Settings discord,
            BackupMoments.Lists moments) {

        public Snapshot {
            Objects.requireNonNull(language, "language");
            Objects.requireNonNull(storage, "storage");
            Objects.requireNonNull(workFolder, "workFolder");
            Objects.requireNonNull(participantTimeout, "participantTimeout");
            Objects.requireNonNull(progressInterval, "progressInterval");
            Objects.requireNonNull(globalExcludes, "globalExcludes");
            Objects.requireNonNull(restore, "restore");
            Objects.requireNonNull(shutdown, "shutdown");
            Objects.requireNonNull(discord, "discord");
            Objects.requireNonNull(moments, "moments");
            sets = List.copyOf(Objects.requireNonNull(sets, "sets"));
            storages = List.copyOf(Objects.requireNonNull(storages, "storages"));
        }

        public Optional<BackupSet> set(String name) {
            for (BackupSet set : sets) {
                if (set.name().value().equals(name)) {
                    return Optional.of(set);
                }
            }
            return Optional.empty();
        }

        public RunBackup.Limits runLimits() {
            return new RunBackup.Limits(freeSpaceFloorBytes, participantTimeout);
        }

        public RestoreArchive.Limits restoreLimits() {
            return new RestoreArchive.Limits(freeSpaceFloorBytes, restore.tokenLife(), restore.databaseFolder());
        }
    }

    public record Restore(String passphraseHash, Duration tokenLife, String databaseFolder) {

        public Restore {
            Objects.requireNonNull(passphraseHash, "passphraseHash");
            Objects.requireNonNull(tokenLife, "tokenLife");
            Objects.requireNonNull(databaseFolder, "databaseFolder");
        }
    }

    public record Shutdown(boolean enabled, String set, Duration limit) {

        public Shutdown {
            Objects.requireNonNull(set, "set");
            Objects.requireNonNull(limit, "limit");
        }
    }

    private final Path file;

    private volatile Snapshot current;

    private final List<Runnable> afterReload = new ArrayList<>();

    public PluginSettings(Path file) {
        this.file = Objects.requireNonNull(file, "file");
        this.current = read();
    }

    public Snapshot current() {
        return current;
    }

    public void afterReload(Runnable action) {
        afterReload.add(Objects.requireNonNull(action, "action"));
    }

    public void reload() {
        this.current = read();
        for (Runnable action : afterReload) {
            action.run();
        }
    }

    private Snapshot read() {
        HoconConfig config = HoconConfig.load(file);
        config.interpolate(System.getenv());

        Excludes global = Excludes.of(config.getList("excludes", String.class));
        return new Snapshot(
                language(config),
                com.uxplima.uxmlib.storage.sql.StorageSettings.read(config, "storage", "backup.db", "uxmbackup_"),
                config.getString("work-folder", "work"),
                config.getInt("compression-level", 5),
                Duration.ofSeconds(config.getInt("participants.timeout-seconds", 30)),
                Duration.ofSeconds(config.getInt("progress.every-seconds", 15)),
                megabytes(config.getLong("free-space-floor-mb", 2048L)),
                config.getBoolean("databases.allow-external-commands", false),
                config.getInt("databases.external-timeout-seconds", 600),
                global,
                readSets(config, global),
                readStorages(config),
                new Restore(
                        config.getString("restore.passphrase-hash", ""),
                        Duration.ofMinutes(config.getInt("restore.token-minutes", 10)),
                        config.getString("restore.database-folder", "uxmbackup-restore")),
                new Shutdown(
                        config.getBoolean("shutdown.enabled", false),
                        config.getString("shutdown.set", "light"),
                        Duration.ofSeconds(config.getInt("shutdown.limit-seconds", 120))),
                new DiscordNotifier.Settings(
                        config.getString("discord.webhook-url", ""),
                        config.getBoolean("discord.on-success", false),
                        config.getBoolean("discord.on-failure", true)),
                new BackupMoments.Lists(
                        config.getList("effects.started", String.class),
                        config.getList("effects.done", String.class),
                        config.getList("effects.partial", String.class),
                        config.getList("effects.failed", String.class),
                        config.getList("effects.refused", String.class)));
    }

    private List<BackupSet> readSets(HoconConfig config, Excludes global) {
        List<BackupSet> sets = new ArrayList<>();
        for (String name : config.keys("sets")) {
            String path = "sets." + name;
            List<SourceSpec> sources = new ArrayList<>();
            for (String world : config.getList(path + ".worlds", String.class)) {
                sources.add(new SourceSpec.World(world));
            }
            for (String each : config.getList(path + ".paths", String.class)) {
                sources.add(new SourceSpec.Files(each));
            }
            sources.addAll(readDatabases(config, path));

            List<StorageId> storages = new ArrayList<>();
            for (String storage : config.getList(path + ".storages", String.class)) {
                storages.add(new StorageId(storage));
            }
            Excludes own = Excludes.of(config.getList(path + ".excludes", String.class));
            sets.add(new BackupSet(
                    new SetName(name),
                    sources,
                    global.and(own),
                    storages,
                    Schedule.of(config.getString(path + ".schedule", ""))));
        }
        return sets;
    }

    private List<SourceSpec> readDatabases(HoconConfig config, String setPath) {
        List<SourceSpec> databases = new ArrayList<>();
        for (String name : config.keys(setPath + ".databases")) {
            String path = setPath + ".databases." + name;
            databases.add(new SourceSpec.Database(
                    name,
                    config.getString(path + ".jdbc-url", ""),
                    config.getString(path + ".username", ""),
                    config.getString(path + ".password", ""),
                    config.getString(path + ".command", "")));
        }
        return databases;
    }

    private List<StorageSettings> readStorages(HoconConfig config) {
        List<StorageSettings> storages = new ArrayList<>();
        for (String id : config.keys("storages")) {
            String path = "storages." + id;
            Retention retention = new Retention(
                    config.getInt(path + ".keep-count", 0),
                    megabytes(config.getLong(path + ".keep-size-mb", 0L)),
                    config.getInt(path + ".keep-days", 0));
            storages.add(new StorageSettings(
                    new StorageId(id),
                    config.getString(path + ".type", "local"),
                    config.getBoolean(path + ".enabled", false),
                    retention,
                    options(config.nodeAt("storages", id))));
        }
        return storages;
    }

    private Map<String, String> options(ConfigurationNode node) {
        Map<String, String> options = new LinkedHashMap<>();
        node.childrenMap().forEach((key, child) -> {
            String value = child.getString();
            if (value != null) {
                options.put(String.valueOf(key), value);
            }
        });
        return options;
    }

    private static long megabytes(long value) {
        return value * 1024L * 1024L;
    }

    private static LanguageSettings language(HoconConfig config) {
        return new LanguageSettings(
                localeOf(config.getString("language.default", "en"), Locale.ENGLISH),
                config.getBoolean("language.follow-client", true),
                forcedLocale(config.getString("language.force", "")));
    }

    private static @Nullable Locale forcedLocale(String tag) {
        return tag.isBlank() ? null : localeOf(tag, Locale.ENGLISH);
    }

    private static Locale localeOf(String tag, Locale fallback) {
        Locale locale = Locale.forLanguageTag(tag.trim().replace('_', '-'));
        return locale.getLanguage().isEmpty() ? fallback : locale;
    }
}
