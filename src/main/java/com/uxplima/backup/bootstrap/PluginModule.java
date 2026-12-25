package com.uxplima.backup.bootstrap;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;

import org.bukkit.plugin.java.JavaPlugin;

import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

import com.uxplima.backup.adapter.inbound.command.BackupCommand;
import com.uxplima.backup.adapter.inbound.command.LanguageSuggestions;
import com.uxplima.backup.adapter.inbound.gui.ArchivesMenu;
import com.uxplima.backup.adapter.inbound.gui.Windows;
import com.uxplima.backup.adapter.inbound.listener.LanguageListener;
import com.uxplima.backup.adapter.inbound.schedule.Schedules;
import com.uxplima.backup.adapter.inbound.schedule.ShutdownBackup;
import com.uxplima.backup.adapter.outbound.BackupMoments;
import com.uxplima.backup.adapter.outbound.BackupPlaceholders;
import com.uxplima.backup.adapter.outbound.ConsoleProgress;
import com.uxplima.backup.adapter.outbound.DiscordNotifier;
import com.uxplima.backup.adapter.outbound.FileAuditLog;
import com.uxplima.backup.adapter.outbound.PaperServerFacts;
import com.uxplima.backup.adapter.outbound.PaperWorldControl;
import com.uxplima.backup.adapter.outbound.PluginHealth;
import com.uxplima.backup.adapter.outbound.PluginSettings;
import com.uxplima.backup.adapter.outbound.RealDisk;
import com.uxplima.backup.adapter.outbound.RealLocalFiles;
import com.uxplima.backup.adapter.outbound.SqlRunHistory;
import com.uxplima.backup.adapter.outbound.UxmParticipants;
import com.uxplima.backup.adapter.outbound.archive.ZipArchives;
import com.uxplima.backup.adapter.outbound.database.ExternalDump;
import com.uxplima.backup.adapter.outbound.database.JdbcDatabaseDumps;
import com.uxplima.backup.adapter.outbound.storage.ConfiguredStorages;
import com.uxplima.backup.application.Passphrase;
import com.uxplima.backup.application.PruneStorages;
import com.uxplima.backup.application.RestoreArchive;
import com.uxplima.backup.application.RunBackup;
import com.uxplima.backup.application.RunLock;
import com.uxplima.backup.application.StorageTally;
import com.uxplima.backup.application.VerifyArchive;
import com.uxplima.backup.application.message.Keys;
import com.uxplima.backup.application.port.BackupStorage;
import com.uxplima.backup.application.port.LocalFiles;
import com.uxplima.backup.application.port.RunHistory;
import com.uxplima.backup.application.port.RunMoments;
import com.uxplima.backup.application.port.WorldControl;
import com.uxplima.backup.domain.ArchiveInfo;
import com.uxplima.uxmlib.bedrock.BedrockDetector;
import com.uxplima.uxmlib.bedrock.BedrockScreen;
import com.uxplima.uxmlib.command.annotation.AnnotatedCommands;
import com.uxplima.uxmlib.command.annotation.CommandMessages;
import com.uxplima.uxmlib.command.annotation.ConfiguredCommands;
import com.uxplima.uxmlib.command.annotation.ParamResolvers;
import com.uxplima.uxmlib.command.annotation.annotations.FromConfig;
import com.uxplima.uxmlib.common.Log;
import com.uxplima.uxmlib.config.ClasspathFiles;
import com.uxplima.uxmlib.gui.CatalogueWords;
import com.uxplima.uxmlib.gui.style.MenuSoundsFile;
import com.uxplima.uxmlib.menu.MenuBasics;
import com.uxplima.uxmlib.menu.Menus;
import com.uxplima.uxmlib.menu.binding.MenuBindings;
import com.uxplima.uxmlib.menu.binding.MenuPlaceholders;
import com.uxplima.uxmlib.menu.render.ItemRenderer;
import com.uxplima.uxmlib.menu.render.MenuRenderer;
import com.uxplima.uxmlib.menu.runtime.MenuListener;
import com.uxplima.uxmlib.menu.spec.MenuSpec;
import com.uxplima.uxmlib.scheduler.PaperScheduler;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.storage.sql.Database;
import com.uxplima.uxmlib.storage.sql.StorageCopy;
import com.uxplima.uxmlib.text.language.FilePlayerLanguages;
import com.uxplima.uxmlib.text.language.LanguageChoices;
import com.uxplima.uxmlib.text.language.LanguageFileUpdates;
import com.uxplima.uxmlib.text.language.LanguageResolver;
import com.uxplima.uxmlib.text.language.LanguageServices;
import com.uxplima.uxmlib.text.language.Languages;
import com.uxplima.uxmlib.text.message.LocaleSource;
import com.uxplima.uxmlib.text.message.MessageCatalog;
import com.uxplima.uxmlib.text.message.Messages;
import com.uxplima.uxmlib.text.style.Styler;
import com.uxplima.uxmlib.text.style.Theme;
import com.uxplima.uxmlib.text.style.ThemeFiles;
import org.jspecify.annotations.Nullable;
import org.spongepowered.configurate.ConfigurateException;

final class PluginModule {

    private static final String THEME_FOLDER = "uxmTheme";

    private static final String MENUS = "menus";

    private static final int WINDOW_ROWS = 6;

    private static final String MESSAGES = "messages";

    private static final String MIGRATIONS = "db/migration";

    private final JavaPlugin plugin;
    private final PluginSettings settings;

    private @Nullable Styler styler;

    private @Nullable Runnable unpublish;

    private @Nullable Messages messages;

    private @Nullable FilePlayerLanguages store;

    private @Nullable LanguageResolver resolver;

    private @Nullable Languages languages;

    private com.uxplima.uxmlib.scheduler.@Nullable TaskHandle saveTask;

    private static final java.time.Duration SAVE_PERIOD = java.time.Duration.ofMinutes(5L);

    private @Nullable Database database;
    private com.uxplima.uxmlib.storage.sql.@org.jspecify.annotations.Nullable StorageSettings storageOpened;
    private @Nullable ConfiguredStorages storages;
    private @Nullable Schedules schedules;
    private @Nullable Menus menus;
    private @Nullable MenuListener menuClicks;
    private @Nullable Windows windows;
    private @Nullable ShutdownBackup shutdownBackup;

    PluginModule(JavaPlugin plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        Path dataFolder = plugin.getDataFolder().toPath();
        extractDefaults(dataFolder);
        this.settings = new PluginSettings(dataFolder.resolve("config.conf"));
    }

    void wire() {
        Path dataFolder = plugin.getDataFolder().toPath();
        Path workDirectory = dataFolder.resolve(settings.current().workFolder());
        Scheduler scheduler = new PaperScheduler(plugin);
        this.languages = readLanguages();
        reportLanguageProblems();

        FilePlayerLanguages chosen =
                FilePlayerLanguages.loadedFrom(plugin.getDataFolder().toPath().resolve("languages.conf"));
        this.store = chosen;

        LanguageResolver languageResolver =
                new LanguageResolver(() -> settings.current().language(), chosen, LanguageServices::registered);
        this.resolver = languageResolver;
        LanguageChoices languageChoices = new LanguageChoices(
                this::foundLocales, languageResolver, settings.current().language());

        Messages messages = buildMessages(languageResolver);
        this.messages = messages;
        settings.afterReload(this::reloadMessages);

        Database openDatabase = openDatabase(dataFolder);
        this.database = openDatabase;
        RunHistory history =
                new SqlRunHistory(openDatabase, settings.current().storage().table("run"), plugin.getSLF4JLogger());
        history.closeInterrupted();

        ConfiguredStorages storages =
                new ConfiguredStorages(() -> settings.current().storages(), dataFolder, plugin.getSLF4JLogger());
        this.storages = storages;
        settings.afterReload(storages::rebuild);

        LocalFiles files = new RealLocalFiles(workDirectory);
        RealDisk disk = new RealDisk();
        PaperServerFacts server = new PaperServerFacts(plugin.getServer(), serverDirectory());
        server.seed();
        plugin.getServer().getPluginManager().registerEvents(server, plugin);
        ZipArchives archives = new ZipArchives(settings.current().compressionLevel());
        JdbcDatabaseDumps databases = new JdbcDatabaseDumps(new ExternalDump(
                settings.current().externalDumpsAllowed(), settings.current().externalDumpTimeoutSeconds()));
        RunLock lock = new RunLock();
        ConsoleProgress progress =
                new ConsoleProgress(plugin.getSLF4JLogger(), settings.current().progressInterval(), line -> {});

        Supplier<List<Path>> ownOutput = () -> {
            List<Path> folders = new ArrayList<>(storages.localFolders());
            folders.add(workDirectory);
            com.uxplima.uxmlib.storage.sql.StorageSettings storage =
                    settings.current().storage();
            if (storage.backend().isFile()) {
                Path database = plugin.getDataFolder().toPath().resolve(storage.file());
                folders.add(database);
                folders.add(database.resolveSibling(database.getFileName() + "-wal"));
                folders.add(database.resolveSibling(database.getFileName() + "-shm"));
            }
            return List.copyOf(folders);
        };

        RunMoments moments = new BackupMoments(
                plugin.getServer(),
                scheduler,
                messages,
                () -> settings.current().moments(),
                styler());
        RunBackup runBackup = new RunBackup(
                archives,
                disk,
                new PaperWorldControl(plugin.getServer(), scheduler),
                server,
                databases,
                storages,
                new UxmParticipants(scheduler),
                history,
                progress,
                lock,
                Clock.systemUTC(),
                workDirectory,
                ownOutput,
                () -> settings.current().runLimits(),
                moments);

        PruneStorages prune = new PruneStorages(storages, Clock.systemUTC());
        VerifyArchive verify = new VerifyArchive(archives, storages, files, workDirectory);
        RestoreArchive restore = new RestoreArchive(
                archives,
                storages,
                server,
                disk,
                files,
                new FileAuditLog(dataFolder.resolve("restores.log"), plugin.getSLF4JLogger()),
                lock,
                Clock.systemUTC(),
                workDirectory,
                () -> settings.current().restoreLimits(),
                () -> Passphrase.of(settings.current().restore().passphraseHash()));

        StorageTally tally = new StorageTally(() -> everythingHeldBy(storages));
        DiscordNotifier discord = new DiscordNotifier(() -> settings.current().discord(), plugin.getSLF4JLogger());
        MenuBindings bindings = new MenuBindings();
        MenuRenderer renderer = new MenuRenderer(
                new ItemRenderer(
                        new CatalogueWords(messages, styler()), () -> styler().theme(), bindings.placeholders()),
                bindings.conditions());
        Menus engine = Menus.builder(renderer, scheduler, bindings.lists())
                .openRegistries(bindings.actions(), bindings.conditions())
                // pair every open falls through to a chest and a Bedrock player is left with a
                .bedrock(BedrockDetector.forServer(plugin.getServer()), BedrockScreen.forServer(plugin.getServer()))
                .build();
        this.menus = engine;
        MenuBasics.register(bindings, engine);
        MenuPlaceholders.registerPaging(bindings.placeholders());
        MenuSoundsFile menuSounds =
                MenuSoundsFile.read(plugin.getDataFolder().toPath().resolve("config.conf"), "menu.sounds");
        settings.afterReload(menuSounds::reload);
        MenuListener clicks = MenuListener.builder(
                        renderer, bindings.actions(), bindings.conditions(), scheduler, plugin)
                .feedback(menuSounds)
                .build();
        clicks.install();
        this.menuClicks = clicks;
        Windows openWindows = new Windows(engine, messages, dataFolder, Log.of(plugin.getLogger()));
        this.windows = openWindows;

        ArchivesMenu menu = new ArchivesMenu(bindings, openWindows, messages, history, verify, scheduler);
        readWindows();
        for (String unanswered : bindings.validate(openWindows.specs())) {
            plugin.getSLF4JLogger().warn("A window file names '{}', and nothing answers it.", unanswered);
        }
        for (MenuSpec spec : openWindows.specs()) {
            for (String button : Windows.overwritten(spec)) {
                plugin.getSLF4JLogger()
                        .warn("'{}' sits in a slot the list is paged through, so a page turn writes over it.", button);
            }
        }

        plugin.getServer().getPluginManager().registerEvents(new LanguageListener(languageResolver), plugin);
        this.saveTask = scheduler.asyncTimer(SAVE_PERIOD, SAVE_PERIOD, handle -> saveChoices());

        registerCommands(
                scheduler,
                messages,
                runBackup,
                prune,
                verify,
                restore,
                history,
                storages,
                lock,
                discord,
                menu,
                languageChoices);

        Schedules started =
                new Schedules(settings, scheduler, runBackup, prune, tally, discord, plugin.getSLF4JLogger());
        started.start();
        this.schedules = started;
        settings.afterReload(started::plan);

        this.shutdownBackup = new ShutdownBackup(
                settings,
                plugin.getServer(),
                new RunBackup(
                        archives,
                        disk,
                        WorldControl.none(),
                        server,
                        databases,
                        storages,
                        new UxmParticipants(scheduler),
                        history,
                        progress,
                        lock,
                        Clock.systemUTC(),
                        workDirectory,
                        ownOutput,
                        () -> settings.current().runLimits(),
                        moments),
                plugin.getSLF4JLogger());

        scheduler.asyncLater(Duration.ofSeconds(5), tally::refresh);

        if (plugin.getServer().getPluginManager().getPlugin("PlaceholderAPI") != null) {
            this.unpublish = new BackupPlaceholders(history, tally, settings)
                    .register(plugin.getPluginMeta().getVersion())
                    .orElse(null);
        }
    }

    private static List<List<ArchiveInfo>> everythingHeldBy(ConfiguredStorages storages) {
        List<List<ArchiveInfo>> everything = new ArrayList<>();
        for (BackupStorage storage : storages.all()) {
            try {
                everything.add(storage.list());
            } catch (Exception unreachable) {
                everything.add(List.of());
            }
        }
        return everything;
    }

    private void registerCommands(
            Scheduler scheduler,
            Messages messages,
            RunBackup runBackup,
            PruneStorages prune,
            VerifyArchive verify,
            RestoreArchive restore,
            RunHistory history,
            ConfiguredStorages storages,
            RunLock lock,
            DiscordNotifier discord,
            ArchivesMenu menu,
            LanguageChoices languageChoices) {
        Path file = plugin.getDataFolder().toPath().resolve("commands.conf");
        ConfiguredCommands commands = ConfiguredCommands.load(file);
        ParamResolvers resolvers = ParamResolvers.withDefaults()
                .messages(CommandMessages.fromCatalogue(messages))
                .locales(Objects.requireNonNull(resolver, "resolver"))
                .replacer(FromConfig.class, commands.replacer())
                .suggestions(LanguageSuggestions.KEY, new LanguageSuggestions(languageChoices));

        if (commands.isEnabled(BackupCommand.KEY, "uxmbackup")) {
            AnnotatedCommands.register(
                    plugin,
                    new BackupCommand(
                            settings,
                            commands,
                            messages,
                            scheduler,
                            runBackup,
                            prune,
                            verify,
                            restore,
                            history,
                            storages,
                            lock,
                            discord,
                            menu,
                            plugin.getPluginMeta().getVersion(),
                            this::healthChecks,
                            languageChoices,
                            () -> settings.current().language()),
                    resolvers,
                    scheduler);
        }
    }

    private java.util.List<com.uxplima.uxmlib.health.HealthCheck> healthChecks() {
        Windows drawn = this.windows;
        Database opened = this.database;
        com.uxplima.uxmlib.storage.sql.StorageSettings openedWith = this.storageOpened;
        ConfiguredStorages places = this.storages;
        return java.util.List.of(
                PluginHealth.storage(
                        () -> opened != null && opened.ping(),
                        () -> opened == null || openedWith == null ? "not open" : openedWith.describe(opened)),
                PluginHealth.content(() -> places == null ? 0 : places.all().size()),
                PluginHealth.windows(() -> drawn == null ? 0 : drawn.specs().size()),
                PluginHealth.placeholders(() -> unpublish != null));
    }

    private Path serverDirectory() {
        Path plugins =
                plugin.getDataFolder().toPath().toAbsolutePath().normalize().getParent();
        Path root = plugins == null ? null : plugins.getParent();
        return root == null ? Path.of(".").toAbsolutePath().normalize() : root;
    }

    private Database openDatabase(Path dataFolder) {
        com.uxplima.uxmlib.storage.sql.StorageSettings storage =
                settings.current().storage();
        Database opened = storage.open(dataFolder, plugin.getName());
        this.storageOpened = storage;
        Consumer<Database> migrate =
                into -> storage.migrate(into, SchemaMigrations.load(getClass().getClassLoader(), MIGRATIONS), "run");
        StorageCopy.atStart(storage, dataFolder, migrate, opened);
        return opened;
    }

    private void takeThePlaceholdersDown() {
        if (unpublish != null) {
            unpublish.run();
            unpublish = null;
        }
    }

    void shutdown() {
        takeThePlaceholdersDown();
        if (saveTask != null) {
            saveTask.cancel();
            saveTask = null;
        }
        saveChoices();
        if (menuClicks != null) {
            menuClicks.uninstall();
            menuClicks = null;
        }
        if (menus != null) {
            menus.shutdown();
            menus = null;
        }
        if (shutdownBackup != null) {
            shutdownBackup.runIfWanted();
            shutdownBackup = null;
        }
        if (schedules != null) {
            schedules.stop();
            schedules = null;
        }
        if (database != null) {
            database.close();
            database = null;
        }
    }

    private Styler styler() {
        if (styler == null) {
            styler = new Styler(loadTheme());
        }
        return styler;
    }

    private Theme loadTheme() {
        Path dataFolder = plugin.getDataFolder().toPath();
        try {
            return ThemeFiles.load(ThemeFiles.shared(dataFolder, THEME_FOLDER), ThemeFiles.own(dataFolder));
        } catch (ConfigurateException | IllegalArgumentException unreadableTheme) {
            plugin.getSLF4JLogger().warn("Cannot read theme.conf. The shipped palette is used.", unreadableTheme);
            return Theme.defaults();
        }
    }

    private Messages buildMessages(LocaleSource locales) {
        return new Messages(loadCatalog(), locales);
    }

    private Locale defaultLocale() {
        return settings.current().language().defaultLocale();
    }

    private void reloadMessages() {
        if (messages == null) {
            return;
        }
        styler().reload(loadTheme());
        this.languages = readLanguages();
        reportLanguageProblems();
        LanguageResolver current = resolver;
        messages.reload(
                loadCatalog(),
                current == null ? LocaleSource.ofDefault(defaultLocale()) : current,
                Map.of(),
                TagResolver.empty());
        readWindows();
    }

    private void readWindows() {
        Windows open = windows;
        if (open != null) {
            open.read(ArchivesMenu.MENU, WINDOW_ROWS);
        }
    }

    private Languages readLanguages() {
        return Languages.load(
                plugin.getDataFolder().toPath().resolve(MESSAGES),
                defaultLocale(),
                getClass().getClassLoader(),
                MESSAGES);
    }

    private void reportLanguageProblems() {
        Languages read = languages;
        if (read == null) {
            return;
        }
        for (String problem : read.problems()) {
            plugin.getSLF4JLogger().warn(problem);
        }
    }

    private MessageCatalog loadCatalog() {
        Languages read = languages;
        if (read == null) {
            read = readLanguages();
            this.languages = read;
        }
        return styler().style(read.catalog(), List.of(Keys.values()), read.entries(), defaultLocale());
    }

    private java.util.Set<Locale> foundLocales() {
        Languages read = languages;
        return read == null ? java.util.Set.of(defaultLocale()) : read.locales();
    }

    private void saveChoices() {
        FilePlayerLanguages open = store;
        if (open == null || !open.dirty()) {
            return;
        }
        try {
            open.save();
        } catch (RuntimeException unwritable) {
            plugin.getSLF4JLogger().warn("Cannot write the language store.", unwritable);
        }
    }

    private void mergeShippedConfig(Path dataFolder) {
        Path file = dataFolder.resolve("config.conf");
        if (!Files.isRegularFile(file)) {
            return;
        }
        try {
            if (PluginSettings.bringUpToDate(file, getClass().getClassLoader())) {
                plugin.getSLF4JLogger()
                        .info("config.conf has the keys this release adds. Nothing you wrote changed, and the"
                                + " file as it was is in backups/.");
            }
        } catch (RuntimeException unreadable) {
            plugin.getSLF4JLogger().warn("config.conf could not be brought up to date: {}", unreadable.getMessage());
        }
    }

    private void extractDefaults(Path dataFolder) {
        saveIfAbsent(dataFolder, "config.conf");
        mergeShippedConfig(dataFolder);
        saveIfAbsent(dataFolder, "commands.conf");
        saveSharedTheme(dataFolder);
        reportCorrectedLines(
                LanguageFileUpdates.bringUpToDate(getClass().getClassLoader(), MESSAGES, dataFolder.resolve(MESSAGES)));
        for (String window : ClasspathFiles.list(getClass().getClassLoader(), MENUS)) {
            saveIfAbsent(dataFolder, MENUS + "/" + window);
        }
    }

    private void saveSharedTheme(Path dataFolder) {
        Path shared = ThemeFiles.shared(dataFolder, THEME_FOLDER);
        if (Files.isRegularFile(shared)) {
            return;
        }
        try (InputStream shipped = plugin.getResource("theme.conf")) {
            if (shipped == null) {
                return;
            }
            Path folder = shared.getParent();
            if (folder != null) {
                Files.createDirectories(folder);
            }
            Files.copy(shipped, shared);
        } catch (IOException unwritable) {
            plugin.getSLF4JLogger()
                    .warn("Cannot write the theme to {}. The shipped palette is used.", shared, unwritable);
        }
    }

    private void saveIfAbsent(Path dataFolder, String resource) {
        if (Files.isRegularFile(dataFolder.resolve(resource))) {
            return;
        }
        plugin.saveResource(resource, false);
    }

    private void reportCorrectedLines(LanguageFileUpdates.Report report) {
        if (!report.updated().isEmpty()) {
            plugin.getSLF4JLogger()
                    .info(
                            "Corrected {} language lines nobody had changed: {}",
                            report.updated().size(),
                            report.updated());
        }
    }
}
