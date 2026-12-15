package com.uxplima.backup.adapter.inbound.command;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;

import com.uxplima.backup.adapter.inbound.gui.ArchivesMenu;
import com.uxplima.backup.adapter.outbound.BackupWords;
import com.uxplima.backup.adapter.outbound.DiscordNotifier;
import com.uxplima.backup.adapter.outbound.PluginSettings;
import com.uxplima.backup.application.Passphrase;
import com.uxplima.backup.application.PruneStorages;
import com.uxplima.backup.application.RestoreArchive;
import com.uxplima.backup.application.RunBackup;
import com.uxplima.backup.application.RunLock;
import com.uxplima.backup.application.VerifyArchive;
import com.uxplima.backup.application.message.Keys;
import com.uxplima.backup.application.port.BackupStorage;
import com.uxplima.backup.application.port.RunHistory;
import com.uxplima.backup.application.port.Storages;
import com.uxplima.backup.application.port.VerifyReport;
import com.uxplima.backup.domain.ArchiveInfo;
import com.uxplima.backup.domain.BackupId;
import com.uxplima.backup.domain.BackupSet;
import com.uxplima.backup.domain.Manifest;
import com.uxplima.backup.domain.RestoreItem;
import com.uxplima.backup.domain.RunRecord;
import com.uxplima.backup.domain.RunState;
import com.uxplima.uxmlib.command.Sender;
import com.uxplima.uxmlib.command.annotation.ConfiguredCommands;
import com.uxplima.uxmlib.command.annotation.PlayerNames;
import com.uxplima.uxmlib.command.annotation.SuggestUsing;
import com.uxplima.uxmlib.command.annotation.annotations.Arg;
import com.uxplima.uxmlib.command.annotation.annotations.Flag;
import com.uxplima.uxmlib.command.annotation.annotations.FromConfig;
import com.uxplima.uxmlib.command.annotation.annotations.Permission;
import com.uxplima.uxmlib.command.annotation.annotations.PlayerOnly;
import com.uxplima.uxmlib.command.annotation.annotations.Subcommand;
import com.uxplima.uxmlib.command.annotation.annotations.Switch;
import com.uxplima.uxmlib.health.HealthCheck;
import com.uxplima.uxmlib.health.HealthReport;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.language.LanguageChoices;
import com.uxplima.uxmlib.text.language.LanguageNames;
import com.uxplima.uxmlib.text.language.LanguageSettings;
import com.uxplima.uxmlib.text.message.MessageKey;
import com.uxplima.uxmlib.text.message.Messages;

@FromConfig(value = BackupCommand.KEY, fallbackName = "uxmbackup", description = "Back the server up")
public final class BackupCommand {

    public static final String KEY = "uxmbackup";

    private final PluginSettings settings;
    private final ConfiguredCommands commands;
    private final Messages messages;
    private final Scheduler scheduler;
    private final RunBackup runBackup;
    private final PruneStorages prune;
    private final VerifyArchive verify;
    private final RestoreArchive restore;
    private final RunHistory history;
    private final Storages storages;
    private final RunLock lock;
    private final DiscordNotifier discord;
    private final ArchivesMenu menu;
    private final String version;

    private final Supplier<List<HealthCheck>> health;
    private final LanguageChoices languageChoices;
    private final Supplier<LanguageSettings> languageSettings;

    public BackupCommand(
            PluginSettings settings,
            ConfiguredCommands commands,
            Messages messages,
            Scheduler scheduler,
            RunBackup runBackup,
            PruneStorages prune,
            VerifyArchive verify,
            RestoreArchive restore,
            RunHistory history,
            Storages storages,
            RunLock lock,
            DiscordNotifier discord,
            ArchivesMenu menu,
            String version,
            Supplier<List<HealthCheck>> health,
            LanguageChoices languageChoices,
            Supplier<LanguageSettings> languageSettings) {
        this.settings = Objects.requireNonNull(settings, "settings");
        this.commands = Objects.requireNonNull(commands, "commands");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.runBackup = Objects.requireNonNull(runBackup, "runBackup");
        this.prune = Objects.requireNonNull(prune, "prune");
        this.verify = Objects.requireNonNull(verify, "verify");
        this.restore = Objects.requireNonNull(restore, "restore");
        this.history = Objects.requireNonNull(history, "history");
        this.storages = Objects.requireNonNull(storages, "storages");
        this.lock = Objects.requireNonNull(lock, "lock");
        this.discord = Objects.requireNonNull(discord, "discord");
        this.menu = Objects.requireNonNull(menu, "menu");
        this.version = Objects.requireNonNull(version, "version");
        this.health = Objects.requireNonNull(health, "health");
        this.languageChoices = Objects.requireNonNull(languageChoices, "languageChoices");
        this.languageSettings = Objects.requireNonNull(languageSettings, "languageSettings");
    }

    @Subcommand("")
    @Permission("uxmbackup.status")
    public void root(Sender sender) {
        messages.send(sender.bukkit(), Keys.USAGE);
    }

    @FromConfig(value = "version", fallbackName = "version", description = "Read the version this server runs")
    @Permission("uxmbackup.status")
    public void version(Sender sender) {
        messages.send(sender.bukkit(), Keys.VERSION, Text.placeholder("version", version));
    }

    @FromConfig(value = "reload", fallbackName = "reload", description = "Read the configuration and the content again")
    @Permission("uxmbackup.reload")
    public void reload(Sender sender) {
        if (isOff(sender, "reload")) {
            return;
        }
        long startedAt = System.nanoTime();
        try {
            settings.reload();
        } catch (RuntimeException reloadFailed) {
            messages.send(sender.bukkit(), Keys.RELOAD_FAILED);
            throw reloadFailed;
        }
        long millis = (System.nanoTime() - startedAt) / 1_000_000L;
        messages.send(sender.bukkit(), Keys.RELOADED, Text.placeholder("ms", String.valueOf(millis)));
    }

    @FromConfig(value = "run", fallbackName = "run", description = "Run one backup set now")
    @Permission("uxmbackup.run")
    public void run(Sender sender, @Arg("set") String set) {
        if (isOff(sender, "run")) {
            return;
        }
        Optional<BackupSet> wanted = settings.current().set(set);
        if (wanted.isEmpty()) {
            messages.send(sender.bukkit(), Keys.RUN_UNKNOWN_SET, Text.placeholder("set", set));
            return;
        }
        messages.send(sender.bukkit(), Keys.RUN_STARTED, Text.placeholder("set", set));
        scheduler.async(() -> {
            RunRecord record = runBackup.run(wanted.get());
            discord.report(record);
            report(sender, record);
            prune.all();
        });
    }

    @FromConfig(value = "list", fallbackName = "list", description = "The backups this server has, newest first")
    @Permission("uxmbackup.list")
    public void list(Sender sender, @Arg(value = "limit", optional = true, def = "10", min = 1, max = 100) int limit) {
        if (isOff(sender, "list")) {
            return;
        }
        scheduler.async(() -> {
            List<RunRecord> runs = history.recent(limit);
            if (runs.isEmpty()) {
                messages.send(sender.bukkit(), Keys.LIST_EMPTY);
                return;
            }
            messages.send(sender.bukkit(), Keys.LIST_HEADER, Text.placeholder("count", String.valueOf(runs.size())));
            for (RunRecord run : runs) {
                messages.send(
                        sender.bukkit(),
                        Keys.LIST_ROW,
                        Text.placeholder("id", run.id().value()),
                        Text.component("state", messages.render(sender.bukkit(), BackupWords.of(run.state()))),
                        Text.placeholder("size", Formats.size(run.bytes())),
                        Text.placeholder("when", Formats.when(run.startedAt())));
            }
        });
    }

    @FromConfig(value = "info", fallbackName = "info", description = "What one backup holds and how big it is")
    @Permission("uxmbackup.list")
    public void info(Sender sender, @Arg("id") String id) {
        if (isOff(sender, "info")) {
            return;
        }
        Optional<BackupId> asked = idOf(sender, id);
        if (asked.isEmpty()) {
            return;
        }
        scheduler.async(() -> {
            Optional<Manifest> manifest = verify.manifestOf(asked.get());
            if (manifest.isEmpty()) {
                messages.send(sender.bukkit(), Keys.INFO_NOT_FOUND, Text.placeholder("id", id));
                return;
            }
            Manifest found = manifest.get();
            messages.send(sender.bukkit(), Keys.INFO_HEADER, Text.placeholder("id", id));
            line(sender, Keys.INFO_LINE, "set", found.set().value());
            line(sender, Keys.INFO_LINE, "taken", Formats.when(found.createdAt()));
            line(sender, Keys.INFO_LINE, "server", found.platform() + " " + found.serverVersion());
            line(sender, Keys.INFO_LINE, "sources", String.join(", ", found.sources()));
            line(sender, Keys.INFO_LINE, "files", String.valueOf(found.entries().size()));
            line(sender, Keys.INFO_LINE, "size", Formats.size(found.totalBytes()));
            line(
                    sender,
                    Keys.INFO_LINE,
                    "plugins",
                    String.valueOf(found.plugins().size()));
        });
    }

    @FromConfig(
            value = "verify",
            fallbackName = "verify",
            description = "Read one backup back and say whether it is whole")
    @Permission("uxmbackup.verify")
    public void verify(Sender sender, @Arg("id") String id) {
        if (isOff(sender, "verify")) {
            return;
        }
        Optional<BackupId> asked = idOf(sender, id);
        if (asked.isEmpty()) {
            return;
        }
        BackupId backup = asked.get();
        messages.send(sender.bukkit(), Keys.VERIFY_RUNNING, Text.placeholder("id", id));
        scheduler.async(() -> {
            Optional<VerifyReport> report = verify.of(backup);
            if (report.isEmpty()) {
                messages.send(sender.bukkit(), Keys.INFO_NOT_FOUND, Text.placeholder("id", id));
                return;
            }
            answer(sender, report.get());
        });
    }

    @FromConfig(
            value = "prune",
            fallbackName = "prune",
            description = "Take the backups the retention rules no longer keep")
    @Permission("uxmbackup.prune")
    public void prune(Sender sender) {
        if (isOff(sender, "prune")) {
            return;
        }
        scheduler.async(() -> {
            messages.send(sender.bukkit(), Keys.PRUNE_HEADER);
            for (PruneStorages.Pruned pruned : prune.all()) {
                if (pruned.isDone()) {
                    messages.send(
                            sender.bukkit(),
                            Keys.PRUNE_ROW,
                            Text.placeholder("storage", pruned.storage().value()),
                            Text.placeholder(
                                    "removed", String.valueOf(pruned.removed().size())),
                            Text.placeholder("kept", String.valueOf(pruned.kept())));
                } else {
                    messages.send(
                            sender.bukkit(),
                            Keys.PRUNE_FAILED,
                            Text.placeholder("storage", pruned.storage().value()),
                            Text.placeholder("detail", pruned.failure()));
                }
            }
        });
    }

    @FromConfig(
            value = "storages",
            fallbackName = "storages",
            description = "Where this server writes its backups, and whether each answers")
    @Permission("uxmbackup.status")
    public void storages(Sender sender) {
        if (isOff(sender, "storages")) {
            return;
        }
        scheduler.async(() -> {
            List<BackupStorage> all = storages.all();
            if (all.isEmpty()) {
                messages.send(sender.bukkit(), Keys.STORAGES_NONE);
                return;
            }
            messages.send(sender.bukkit(), Keys.STORAGES_HEADER);
            for (BackupStorage storage : all) {
                boolean reachable = storage.isReachable();
                long bytes = 0L;
                int count = 0;
                if (reachable) {
                    try {
                        List<ArchiveInfo> held = storage.list();
                        count = held.size();
                        for (ArchiveInfo archive : held) {
                            bytes += archive.bytes();
                        }
                    } catch (Exception cannotList) {
                        reachable = false;
                    }
                }
                messages.send(
                        sender.bukkit(),
                        Keys.STORAGES_ROW,
                        Text.placeholder("id", storage.id().value()),
                        Text.placeholder("reach", reachable ? "reachable" : "unreachable"),
                        Text.placeholder("count", String.valueOf(count)),
                        Text.placeholder("size", Formats.size(bytes)));
            }
        });
    }

    @FromConfig(value = "status", fallbackName = "status", description = "What is running now and what is due next")
    @Permission("uxmbackup.status")
    public void status(Sender sender) {
        if (isOff(sender, "status")) {
            return;
        }
        Optional<BackupId> running = lock.held();
        if (running.isPresent()) {
            messages.send(
                    sender.bukkit(),
                    Keys.STATUS_RUNNING,
                    Text.placeholder("id", running.get().value()),
                    Text.placeholder(
                            "since", running.get().at().map(Formats::when).orElse("-")));
        } else {
            messages.send(sender.bukkit(), Keys.STATUS_IDLE);
        }
        messages.send(sender.bukkit(), Keys.STATUS_HEADER);
        PluginSettings.Snapshot now = settings.current();
        line(sender, Keys.STATUS_LINE, "sets", String.valueOf(now.sets().size()));
        line(sender, Keys.STATUS_LINE, "storages", String.valueOf(storages.all().size()));
        line(sender, Keys.STATUS_LINE, "version", version);
        for (BackupSet set : now.sets()) {
            line(
                    sender,
                    Keys.STATUS_LINE,
                    set.name().value(),
                    set.isScheduled() ? set.schedule().written() : "on command");
        }
    }

    @FromConfig(value = "menu", fallbackName = "menu", description = "Open the window of archives")
    @Permission("uxmbackup.menu")
    public void menu(Sender sender) {
        if (isOff(sender, "menu")) {
            return;
        }
        Optional<Player> player = sender.player();
        if (player.isEmpty()) {
            messages.send(sender.bukkit(), Keys.PLAYER_ONLY);
            return;
        }
        menu.open(player.get());
    }

    @FromConfig(
            value = "restore",
            fallbackName = "restore",
            description = "The three levels of putting an archive back")
    @Permission("uxmbackup.restore")
    public void restore(
            Sender sender,
            @Arg("id") String id,
            @Flag("to") String to,
            @Flag("token") String token,
            @Flag("passphrase") String passphrase,
            @Switch("in-place") boolean inPlace) {
        if (isOff(sender, "restore")) {
            return;
        }
        Optional<BackupId> asked = idOf(sender, id);
        if (asked.isEmpty()) {
            return;
        }
        BackupId backup = asked.get();
        RestoreArchive.Actor actor = actorOf(sender);
        scheduler.async(() -> {
            if (to != null && !to.isBlank()) {
                answer(sender, restore.extractTo(backup, Path.of(to), actor));
                return;
            }
            if (token != null && !token.isBlank()) {
                answer(sender, restore.commit(backup, token, passphrase == null ? "" : passphrase, actor));
                return;
            }
            if (!inPlace) {
                answer(sender, restore.plan(backup, actor));
                return;
            }
            answer(sender, restore.plan(backup, actor));
        });
    }

    @FromConfig(
            value = "hash",
            fallbackName = "hash",
            description = "Turn a passphrase into the line that goes into config.conf")
    @Permission("uxmbackup.restore")
    public void hash(Sender sender, @Arg(value = "passphrase", greedy = true) String passphrase) {
        if (isOff(sender, "hash")) {
            return;
        }
        if (!(sender.bukkit() instanceof ConsoleCommandSender)) {
            messages.send(sender.bukkit(), Keys.RESTORE_CONSOLE_ONLY);
            return;
        }
        messages.send(sender.bukkit(), Keys.RESTORE_HASHED, Text.placeholder("hash", Passphrase.hash(passphrase)));
    }

    private void answer(Sender sender, RestoreArchive.Outcome outcome) {
        switch (outcome) {
            case RestoreArchive.Outcome.Refused refused -> refused(sender, refused);
            case RestoreArchive.Outcome.Planned planned -> plan(sender, planned.plan());
            case RestoreArchive.Outcome.Extracted extracted ->
                messages.send(
                        sender.bukkit(),
                        Keys.RESTORE_EXTRACTED,
                        Text.placeholder("id", extracted.id().value()),
                        Text.placeholder("target", extracted.target().toString()));
            case RestoreArchive.Outcome.Restored restored -> restored(sender, restored);
        }
    }

    private void restored(Sender sender, RestoreArchive.Outcome.Restored restored) {
        messages.send(
                sender.bukkit(),
                Keys.RESTORE_DONE,
                Text.placeholder("id", restored.id().value()));
        for (String aside : restored.asides()) {
            messages.send(sender.bukkit(), Keys.RESTORE_ASIDE, Text.placeholder("name", aside));
        }
        for (RestoreItem item : restored.items()) {
            if (item.kind() == RestoreItem.Kind.DATABASE) {
                messages.send(
                        sender.bukkit(),
                        Keys.RESTORE_DATABASE_HINT,
                        Text.placeholder("folder", settings.current().restore().databaseFolder()));
                return;
            }
        }
    }

    private void plan(Sender sender, RestoreArchive.Plan plan) {
        messages.send(
                sender.bukkit(),
                Keys.RESTORE_PLAN_HEADER,
                Text.placeholder("id", plan.id().value()));
        for (RestoreItem item : plan.items()) {
            messages.send(
                    sender.bukkit(),
                    Keys.RESTORE_PLAN_ROW,
                    Text.component("kind", messages.render(sender.bukkit(), BackupWords.of(item.kind()))),
                    Text.placeholder("target", item.target()),
                    Text.placeholder("size", Formats.size(item.bytes())));
        }
        messages.send(
                sender.bukkit(),
                Keys.RESTORE_PLAN_FOOTER,
                Text.placeholder("id", plan.id().value()),
                Text.placeholder("token", plan.token()),
                Text.placeholder(
                        "minutes",
                        String.valueOf(settings.current().restore().tokenLife().toMinutes())));
    }

    private void refused(Sender sender, RestoreArchive.Outcome.Refused refused) {
        switch (refused.why()) {
            case NOT_CONSOLE -> messages.send(sender.bukkit(), Keys.RESTORE_CONSOLE_ONLY);
            case PLAYERS_ONLINE ->
                messages.send(
                        sender.bukkit(), Keys.RESTORE_PLAYERS_ONLINE, Text.placeholder("count", refused.detail()));
            case NO_PASSPHRASE -> messages.send(sender.bukkit(), Keys.RESTORE_NO_PASSPHRASE);
            case WRONG_PASSPHRASE -> messages.send(sender.bukkit(), Keys.RESTORE_WRONG_PASSPHRASE);
            case NO_PLAN -> messages.send(sender.bukkit(), Keys.RESTORE_NO_PLAN);
            case WRONG_TOKEN -> messages.send(sender.bukkit(), Keys.RESTORE_WRONG_TOKEN);
            case PLAN_EXPIRED -> messages.send(sender.bukkit(), Keys.RESTORE_EXPIRED);
            case NOT_FOUND ->
                messages.send(sender.bukkit(), Keys.RESTORE_NOT_FOUND, Text.placeholder("id", refused.detail()));
            case DAMAGED ->
                messages.send(sender.bukkit(), Keys.RESTORE_DAMAGED, Text.placeholder("detail", refused.detail()));
            case NO_ROOM ->
                messages.send(sender.bukkit(), Keys.RESTORE_NO_ROOM, Text.placeholder("detail", refused.detail()));
            case BUSY -> messages.send(sender.bukkit(), Keys.RESTORE_BUSY, Text.placeholder("id", refused.detail()));
            case FAILED ->
                messages.send(sender.bukkit(), Keys.RESTORE_FAILED, Text.placeholder("detail", refused.detail()));
        }
    }

    private void answer(Sender sender, VerifyReport report) {
        if (report.isWhole()) {
            messages.send(
                    sender.bukkit(),
                    Keys.VERIFY_WHOLE,
                    Text.placeholder("id", report.id().value()),
                    Text.placeholder("checked", String.valueOf(report.checked())));
            return;
        }
        messages.send(
                sender.bukkit(),
                Keys.VERIFY_BROKEN,
                Text.placeholder("id", report.id().value()),
                Text.placeholder("missing", String.valueOf(report.missing().size())),
                Text.placeholder("damaged", String.valueOf(report.damaged().size())));
    }

    private void report(Sender sender, RunRecord record) {
        if (record.state() == RunState.DONE) {
            messages.send(
                    sender.bukkit(),
                    Keys.RUN_DONE,
                    Text.placeholder("id", record.id().value()),
                    Text.placeholder("size", Formats.size(record.bytes())),
                    Text.placeholder("took", Formats.took(record.took())));
            return;
        }
        if (record.state() == RunState.PARTIAL) {
            messages.send(
                    sender.bukkit(),
                    Keys.RUN_PARTIAL,
                    Text.placeholder("id", record.id().value()));
            return;
        }
        Keys key = record.state() == RunState.REFUSED ? Keys.RUN_REFUSED : Keys.RUN_FAILED;
        messages.send(sender.bukkit(), key, Text.placeholder("detail", record.detail() == null ? "" : record.detail()));
    }

    private Optional<BackupId> idOf(Sender sender, String id) {
        Optional<BackupId> parsed = BackupId.parse(id);
        if (parsed.isEmpty()) {
            messages.send(sender.bukkit(), Keys.INVALID_NAME, Text.placeholder("id", id));
        }
        return parsed;
    }

    private void line(Sender sender, MessageKey key, String name, String detail) {
        messages.send(sender.bukkit(), key, Text.placeholder("name", name), Text.placeholder("detail", detail));
    }

    private RestoreArchive.Actor actorOf(Sender sender) {
        boolean console = sender.bukkit() instanceof ConsoleCommandSender;
        Optional<Player> player = sender.player();
        return new RestoreArchive.Actor(
                sender.bukkit().getName(),
                console,
                player.map(who -> who.getAddress() == null
                                ? "unknown"
                                : who.getAddress().toString())
                        .orElse("console"));
    }

    private boolean isOff(Sender sender, String name) {
        if (commands.isBranchEnabled(KEY, name)) {
            return false;
        }
        messages.send(sender.bukkit(), Keys.COMMAND_TURNED_OFF, Text.placeholder("name", name));
        return true;
    }

    @FromConfig(
            value = "doctor",
            fallbackName = "doctor",
            description = "Say how this plugin is, in one line per thing that can be wrong")
    @Permission("uxmbackup.doctor")
    public void doctor(Sender sender) {
        if (isOff(sender, "doctor")) {
            return;
        }
        messages.send(sender.bukkit(), Keys.DOCTOR_HEADER);
        scheduler.async(() -> say(sender, HealthReport.run(health.get())));
    }

    private void say(Sender sender, HealthReport report) {
        for (HealthReport.Entry entry : report.entries()) {
            messages.send(
                    sender.bukkit(),
                    switch (entry.result().status()) {
                        case OK -> Keys.DOCTOR_OK;
                        case WARN -> Keys.DOCTOR_WARN;
                        case FAIL -> Keys.DOCTOR_FAIL;
                    },
                    Text.placeholder("check", entry.name()),
                    Text.placeholder("said", entry.result().message()));
        }
        messages.send(sender.bukkit(), report.hasFailure() ? Keys.DOCTOR_UNWELL : Keys.DOCTOR_WELL);
    }

    @FromConfig(
            value = "lang",
            fallbackName = "lang",
            description = "Say what language this player reads, and what else this server has")
    @Permission("uxmbackup.language")
    @PlayerOnly
    public void language(Sender sender) {
        Player player = languagePlayer(sender);
        messages.send(
                player,
                Keys.LANGUAGE_CURRENT,
                Text.placeholder("language", LanguageNames.of(messages.localeOf(player))));
        messages.send(player, Keys.LANGUAGE_CHOICES, Text.component("languages", availableLanguages(player)));
    }

    @FromConfig(
            value = "lang-set",
            fallbackName = "lang set",
            description = "Read this plugin in one language, whatever the client is set to")
    @Permission("uxmbackup.language")
    @PlayerOnly
    public void setLanguage(Sender sender, @Arg("language") @SuggestUsing(LanguageSuggestions.KEY) String language) {
        Player player = languagePlayer(sender);
        if (refusedBecauseForced(player)) {
            return;
        }
        Optional<Locale> wanted = languageChoices.parse(language);
        if (wanted.isEmpty()) {
            messages.send(
                    player,
                    Keys.LANGUAGE_UNKNOWN,
                    Text.placeholder("input", language),
                    Text.component("languages", availableLanguages(player)));
            return;
        }
        Locale locale = wanted.get();
        if (locale.equals(messages.localeOf(player))) {
            messages.send(player, Keys.LANGUAGE_ALREADY, Text.placeholder("language", LanguageNames.of(locale)));
            return;
        }
        languageChoices.choose(player.getUniqueId(), locale);
        messages.send(player, Keys.LANGUAGE_CHANGED, Text.placeholder("language", LanguageNames.of(locale)));
    }

    @FromConfig(
            value = "lang-reset",
            fallbackName = "lang reset",
            description = "Follow the client again, as a player who never chose anything does")
    @Permission("uxmbackup.language")
    @PlayerOnly
    public void resetLanguage(Sender sender) {
        Player player = languagePlayer(sender);
        if (refusedBecauseForced(player)) {
            return;
        }
        languageChoices.reset(player.getUniqueId());
        messages.send(player, Keys.LANGUAGE_RESET);
    }

    @FromConfig(
            value = "lang-set-player",
            fallbackName = "lang set-player",
            description = "Set the language another player reads")
    @Permission("uxmbackup.player-language")
    public void setLanguageOf(
            Sender sender,
            @Arg("player") @SuggestUsing(PlayerNames.KEY) String name,
            @Arg("language") @SuggestUsing(LanguageSuggestions.KEY) String language) {
        anotherPlayer().set(sender.bukkit(), name, language);
    }

    @FromConfig(
            value = "lang-reset-player",
            fallbackName = "lang reset-player",
            description = "Clear the language another player chose")
    @Permission("uxmbackup.player-language")
    public void resetLanguageOf(Sender sender, @Arg("player") @SuggestUsing(PlayerNames.KEY) String name) {
        anotherPlayer().reset(sender.bukkit(), name);
    }

    private LanguageOfAnotherPlayer anotherPlayer() {
        return new LanguageOfAnotherPlayer(
                messages, languageChoices, () -> languageSettings.get().forcedLocale());
    }

    private Component availableLanguages(Player player) {
        Component separator = messages.render(player, Keys.LANGUAGE_SEPARATOR);
        return Component.join(
                JoinConfiguration.separator(separator),
                languageChoices.available().stream()
                        .map(locale -> Component.text(LanguageNames.of(locale)))
                        .toList());
    }

    private boolean refusedBecauseForced(Player player) {
        Optional<Locale> forced = languageSettings.get().forcedLocale();
        if (forced.isEmpty()) {
            return false;
        }
        messages.send(player, Keys.LANGUAGE_FORCED, Text.placeholder("language", LanguageNames.of(forced.get())));
        return true;
    }

    private Player languagePlayer(Sender sender) {
        if (sender.bukkit() instanceof Player player) {
            return player;
        }
        throw new IllegalStateException(
                "a player-only command reached a " + sender.bukkit().getClass());
    }
}
