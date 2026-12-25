package com.uxplima.backup.application.message;

import com.uxplima.uxmlib.text.message.MessageKey;

public enum Keys implements MessageKey {
    LANGUAGE_CURRENT("language.current", "<tag:'BACKUP'> <body>You read this in <value><language><body>."),
    LANGUAGE_CHOICES("language.choices", "<tag:'BACKUP'> <body>You may read it in <value><languages><body>."),
    LANGUAGE_CHANGED("language.changed", "<tag:'BACKUP'> <body>You now read this in <value><language><body>."),
    LANGUAGE_ALREADY("language.already", "<tag:'BACKUP'> <body>You already read this in <value><language><body>."),
    LANGUAGE_RESET("language.reset", "<tag:'BACKUP'> <body>You no longer have a language of your own."),
    LANGUAGE_SEPARATOR("language.separator", "<dim>, "),
    LANGUAGE_UNKNOWN(
            "language.unknown",
            "<etag:'ERROR'> <body>This server has no <value><input><body>. It has <value><languages><body>."),
    LANGUAGE_FORCED(
            "language.forced",
            "<etag:'ERROR'> <body>This server reads one language, and it is <value><language><body>."),
    LANGUAGE_SET_PLAYER(
            "language.set-player", "<tag:'BACKUP'> <value><player><body> now reads <value><language><body>."),
    LANGUAGE_SET_PLAYER_AWAY(
            "language.set-player-away",
            "<tag:'BACKUP'> <value><player><body> is away and reads <value><language><body> from their next join."),
    LANGUAGE_RESET_PLAYER(
            "language.reset-player", "<tag:'BACKUP'> <value><player><body> no longer has a language of their own."),
    LANGUAGE_RESET_PLAYER_AWAY(
            "language.reset-player-away",
            "<tag:'BACKUP'> <value><player><body> is away, and their language is cleared at their next join."),
    LANGUAGE_FORCED_ANYWAY(
            "language.forced-anyway",
            "<tag:'BACKUP'> <body>It is kept, and everyone reads <value><language><body> while that is forced."),
    LANGUAGE_UNKNOWN_PLAYER(
            "language.unknown-player", "<etag:'ERROR'> <body>Nobody called <value><input><body> has played here."),

    USAGE("admin.usage", "<tag:'BACKUP'> <body>Add <value>help<body> after this command to see everything it does."),
    VERSION("admin.version", "<tag:'BACKUP'> <body>uxmBackup <value><version>"),
    RELOADED("admin.reloaded", "<tag:'BACKUP'> <body>The configuration is loaded again, in <value><ms><body> ms."),
    RELOAD_FAILED("admin.reload-failed", "<etag:'ERROR'> <body>The reload failed. The console holds the reason."),

    NO_PERMISSION("error.no-permission", "<etag:'ERROR'> <body>You do not have permission to do that."),
    PLAYER_ONLY("error.player-only", "<etag:'ERROR'> <body>Only a player can run this command."),
    INVALID_NAME(
            "error.invalid-name", "<etag:'ERROR'> <body>A name holds lower-case letters, digits and hyphens only."),

    RUN_STARTED("run.started", "<tag:'BACKUP'> <body>The set <value><set><body> is running. The console follows it."),
    RUN_DONE(
            "run.done",
            "<tag:'BACKUP'> <body><value><id><body> is written: <value><size><body>, in <value><took><body>."),
    RUN_PARTIAL(
            "run.partial",
            "<tag:'WARNING'> <body><value><id><body> is written, and it did not reach every storage. The console holds the reason."),
    RUN_FAILED("run.failed", "<etag:'ERROR'> <body>The run failed: <subtext><detail>"),
    RUN_REFUSED("run.refused", "<etag:'ERROR'> <body>The run was refused: <subtext><detail>"),
    RUN_UNKNOWN_SET("run.unknown-set", "<etag:'ERROR'> <body>There is no set named <value><set><body>."),

    LIST_HEADER("list.header", "<h:'Backups'> <subtext><count> runs"),
    WORD_STATE_RUNNING("words.state.running", "running"),
    WORD_STATE_DONE("words.state.done", "finished"),
    WORD_STATE_PARTIAL("words.state.partial", "partly finished"),
    WORD_STATE_FAILED("words.state.failed", "failed"),
    WORD_STATE_REFUSED("words.state.refused", "refused"),
    WORD_KIND_WORLD("words.kind.world", "world"),
    WORD_KIND_FILES("words.kind.files", "files"),
    WORD_KIND_DATABASE("words.kind.database", "database dump"),
    LIST_ROW(
            "list.row",
            "<dim>- <value><id> <dim>| <body><caps><state></caps> <dim>| <body><size> <dim>| <subtext><when>"),
    LIST_EMPTY("list.empty", "<tag:'BACKUP'> <body>Nothing has been backed up yet."),

    INFO_HEADER("info.header", "<h:'Archive'> <value><id>"),
    INFO_LINE("info.line", "<dim>- <body><caps><name></caps><dim>: <value><detail>"),
    INFO_NOT_FOUND("info.not-found", "<etag:'ERROR'> <body>No storage holds <value><id><body>."),

    VERIFY_RUNNING("verify.running", "<tag:'BACKUP'> <body>Reading <value><id><body>. A large archive takes a while."),
    VERIFY_WHOLE(
            "verify.whole", "<tag:'BACKUP'> <body><value><id><body> is whole: <value><checked><body> files checked."),
    VERIFY_BROKEN(
            "verify.broken",
            "<etag:'ERROR'> <body><value><id><body> is not whole: <value><missing><body> missing, <value><damaged><body> damaged."),

    PRUNE_HEADER("prune.header", "<h:'Prune'> <subtext>oldest first"),
    PRUNE_ROW("prune.row", "<dim>- <value><storage><dim>: <body>removed <value><removed><body>, kept <value><kept>"),
    PRUNE_FAILED("prune.failed", "<tag:'WARNING'> <body><value><storage><body> was not pruned: <subtext><detail>"),

    STORAGES_HEADER("storages.header", "<h:'Storages'>"),
    STORAGES_ROW(
            "storages.row",
            "<dim>- <value><id> <dim>| <body><caps><reach></caps> <dim>| <body><count> archives <dim>| <body><size>"),
    STORAGES_REACHABLE("storages.reachable", "reachable"),
    STORAGES_UNREACHABLE("storages.unreachable", "unreachable"),
    STORAGES_NONE("storages.none", "<etag:'ERROR'> <body>No storage is turned on. Nothing can be backed up."),

    STATUS_HEADER("status.header", "<h:'uxmBackup'>"),
    STATUS_LINE("status.line", "<dim>- <body><caps><name></caps><dim>: <value><detail>"),
    STATUS_RUNNING("status.running", "<tag:'BACKUP'> <body><value><id><body> is running, since <value><since><body>."),
    STATUS_IDLE("status.idle", "<tag:'BACKUP'> <body>Nothing is running."),

    RESTORE_CONSOLE_ONLY(
            "restore.console-only",
            "<etag:'ERROR'> <body>A restore is run from the console only. No permission grants it in game."),
    RESTORE_PLAYERS_ONLINE(
            "restore.players-online",
            "<etag:'ERROR'> <body><value><count><body> players are online. Empty the server first."),
    RESTORE_NO_PASSPHRASE(
            "restore.no-passphrase",
            "<etag:'ERROR'> <body>No restore passphrase is set. Run <value>hash<body> and write the line into config.conf."),
    RESTORE_WRONG_PASSPHRASE("restore.wrong-passphrase", "<etag:'ERROR'> <body>That is not the passphrase."),
    RESTORE_PLAN_HEADER("restore.plan-header", "<h:'Restore'> <value><id>"),
    RESTORE_PLAN_ROW("restore.plan-row", "<dim>- <body><caps><kind></caps> <value><target> <dim>(<body><size><dim>)"),
    RESTORE_PLAN_FOOTER(
            "restore.plan-footer",
            "<tag:'WARNING'> <body>Type <value>restore <id> <token> <passphrase><body> within <value><minutes><body> minutes to do this."),
    RESTORE_NO_PLAN("restore.no-plan", "<etag:'ERROR'> <body>Nothing is planned. Run the first step again."),
    RESTORE_WRONG_TOKEN("restore.wrong-token", "<etag:'ERROR'> <body>That token does not belong to this archive."),
    RESTORE_EXPIRED("restore.expired", "<etag:'ERROR'> <body>The token has run out. Run the first step again."),
    RESTORE_NO_ROOM("restore.no-room", "<etag:'ERROR'> <body>There is not room for both copies: <subtext><detail>"),
    RESTORE_DAMAGED(
            "restore.damaged",
            "<etag:'ERROR'> <body>This archive is not whole, so it will not be put over live data: <subtext><detail>"),
    RESTORE_BUSY("restore.busy", "<etag:'ERROR'> <body><value><id><body> is already in flight."),
    RESTORE_NOT_FOUND("restore.not-found", "<etag:'ERROR'> <body>No storage holds <value><id><body>."),
    RESTORE_FAILED("restore.failed", "<etag:'ERROR'> <body>The restore failed: <subtext><detail>"),
    RESTORE_DONE(
            "restore.done", "<tag:'BACKUP'> <body><value><id><body> is back. The old data is renamed, not removed."),
    RESTORE_ASIDE("restore.aside", "<dim>- <subtext>renamed aside: <value><name>"),
    RESTORE_DATABASE_HINT(
            "restore.database-hint",
            "<tag:'WARNING'> <body>A database dump is written to <value><folder><body>. Import it yourself: this plugin never writes over a live database."),
    RESTORE_EXTRACTED(
            "restore.extracted", "<tag:'BACKUP'> <body><value><id><body> is extracted to <value><target><body>."),
    RESTORE_HASHED(
            "restore.hashed",
            "<tag:'BACKUP'> <body>Write this line into config.conf under <value>restore.passphrase-hash<body>: <value><hash>"),

    MENU_TITLE("menu.title", "Backups"),
    MENU_MISSING("menu.missing", "<etag:'ERROR'> <body>The window <value><menu><body> has no file."),
    MENU_LORE_DESCRIPTION("menu.lore.description", "Description"),
    MENU_LORE_DETAILS("menu.lore.details", "Details"),
    MENU_BUTTON_PREVIOUS("menu.button.previous", "<accent>← Previous page"),
    MENU_BUTTON_NEXT("menu.button.next", "<accent>→ Next page"),

    MENU_ARCHIVE_TITLE("menu.archive.title", "<id>"),
    MENU_ARCHIVE_CRUMB("menu.archive.crumb", "Archive"),
    MENU_ARCHIVE_DESCRIPTION(
            "menu.archive.description", "One finished run of a set.\nEverything it holds is listed in its manifest."),
    MENU_ARCHIVE_SET_LABEL("menu.archive.set.label", "Set"),
    MENU_ARCHIVE_SET_VALUE("menu.archive.set.value", "<set>"),
    MENU_ARCHIVE_SIZE_LABEL("menu.archive.size.label", "Size"),
    MENU_ARCHIVE_SIZE_VALUE("menu.archive.size.value", "<size>"),
    MENU_ARCHIVE_WHEN_LABEL("menu.archive.when.label", "Taken"),
    MENU_ARCHIVE_WHEN_VALUE("menu.archive.when.value", "<when>"),
    MENU_ARCHIVE_DONE_LABEL("menu.archive.done.label", "State"),
    MENU_ARCHIVE_DONE_VALUE("menu.archive.done.value", "<good>whole"),
    MENU_ARCHIVE_PARTIAL_LABEL("menu.archive.partial.label", "State"),
    MENU_ARCHIVE_PARTIAL_VALUE("menu.archive.partial.value", "<warn>partial"),
    MENU_ARCHIVE_FAILED_LABEL("menu.archive.failed.label", "State"),
    MENU_ARCHIVE_FAILED_VALUE("menu.archive.failed.value", "<bad>failed"),
    MENU_ARCHIVE_STORAGES_LABEL("menu.archive.storages.label", "Kept in"),
    MENU_ARCHIVE_STORAGES_VALUE("menu.archive.storages.value", "<storages>"),
    MENU_ARCHIVE_ACTION("menu.archive.action", "<cta>Click<subtext> to check it against its manifest"),

    MENU_RUNNING_TITLE("menu.running.title", "<id>"),
    MENU_RUNNING_CRUMB("menu.running.crumb", "In flight"),
    MENU_RUNNING_DESCRIPTION("menu.running.description", "This run has not finished.\nThe console follows it."),
    MENU_RUNNING_SET_LABEL("menu.running.set.label", "Set"),
    MENU_RUNNING_SET_VALUE("menu.running.set.value", "<set>"),
    MENU_RUNNING_SIZE_LABEL("menu.running.size.label", "Size"),
    MENU_RUNNING_SIZE_VALUE("menu.running.size.value", "<size>"),
    MENU_RUNNING_WHEN_LABEL("menu.running.when.label", "Started"),
    MENU_RUNNING_WHEN_VALUE("menu.running.when.value", "<when>"),
    MENU_RUNNING_RUNNING_LABEL("menu.running.running.label", "State"),
    MENU_RUNNING_RUNNING_VALUE("menu.running.running.value", "<value>running"),
    MENU_RUNNING_STORAGES_LABEL("menu.running.storages.label", "Kept in"),
    MENU_RUNNING_STORAGES_VALUE("menu.running.storages.value", "<storages>"),
    MENU_RUNNING_ACTION("menu.running.action", "<subtext>Wait for it to finish"),

    MENU_EMPTY_TITLE("menu.empty.title", "Nothing yet"),
    MENU_EMPTY_CRUMB("menu.empty.crumb", "Backups"),
    MENU_EMPTY_DESCRIPTION(
            "menu.empty.description", "No set has finished a run.\nRun one, and its archive appears here."),

    COMMAND_TURNED_OFF("command.turned-off", "<etag:'ERROR'> <body>The operator has turned <value><name><body> off."),

    COMMAND_NO_PERMISSION("command.no-permission", "<etag:'ERROR'> <body>You do not have permission to do that."),

    COMMAND_PLAYER_ONLY("command.player-only", "<etag:'ERROR'> <body>Only a player can run this command."),
    COMMAND_INVALID_VALUE(
            "command.invalid-value",
            "<etag:'ERROR'> <body><value><input><body> is not a valid <value><argument><body>."),
    COMMAND_INVALID_VALUE_WHY(
            "command.invalid-value-why",
            "<etag:'ERROR'> <body><value><input><body> is not a valid <value><argument><body>: <subtext><reason>"),
    COMMAND_NOT_ONE_OF(
            "command.not-one-of",
            "<etag:'ERROR'> <body><value><input><body> is not a valid <value><argument><body>. Try one of <value><allowed><body>."),
    COMMAND_INVALID_ARGUMENT("command.invalid-argument", "<etag:'ERROR'> <body><detail>"),
    COMMAND_BAD_ARGUMENT("command.bad-argument", "<etag:'ERROR'> <body>That argument is not valid."),
    COMMAND_INTERNAL_ERROR(
            "command.internal-error",
            "<etag:'ERROR'> <body>Something went wrong while running this command. The console holds the reason."),
    COMMAND_ON_COOLDOWN(
            "command.on-cooldown", "<etag:'ERROR'> <body>Wait <value><time><body> before you use this again."),
    COMMAND_USAGE_HEADER("command.usage-header", "<h:'Usage'>"),
    COMMAND_HELP_HEADER(
            "command.help-header", "<h:'Help'> <dim>/<value><command> <dim>(<value><page><dim>/<value><pages><dim>)"),
    COMMAND_HELP_ENTRY("command.help-entry", "<value>/<command><dim><arguments> • <subtext><description>"),
    COMMAND_HELP_ENTRY_BARE("command.help-entry-bare", "<value>/<command><dim><arguments>"),
    COMMAND_HELP_FILL_HINT("command.help-fill-hint", "<subtext>Click to write this command."),
    COMMAND_HELP_PAGE_HINT("command.help-page-hint", "<subtext>Page <value><page>"),
    COMMAND_HELP_PREVIOUS("command.help-previous", "<value>« previous"),
    COMMAND_HELP_NEXT("command.help-next", "<value>next »"),

    DOCTOR_HEADER("admin.doctor.header", "<h:'How this plugin is'>"),
    DOCTOR_OK("admin.doctor.ok", "<good>ok<body>  <value><check><body>: <subtext><said>"),
    DOCTOR_WARN("admin.doctor.warn", "<warn>warn<body>  <value><check><body>: <subtext><said>"),
    DOCTOR_FAIL("admin.doctor.fail", "<bad>fail<body>  <value><check><body>: <subtext><said>"),
    DOCTOR_WELL("admin.doctor.well", "<tag:'BACKUP'> <body>Everything answered."),
    DOCTOR_UNWELL(
            "admin.doctor.unwell",
            "<etag:'ERROR'> <body>Something is wrong above. The console carries the whole of it."),
    DOCTOR_CHECK_STORAGE("admin.doctor.check.storage", "storage"),
    DOCTOR_CHECK_CONTENT("admin.doctor.check.content", "content"),
    DOCTOR_CHECK_WINDOWS("admin.doctor.check.windows", "menus"),
    DOCTOR_CHECK_PLACEHOLDERS("admin.doctor.check.placeholders", "placeholders"),
    DOCTOR_STORAGE_ANSWERED("admin.doctor.storage.answered", "the database answered: <where>"),
    DOCTOR_STORAGE_SILENT("admin.doctor.storage.silent", "the storage did not answer, so no backup history is kept"),
    DOCTOR_CONTENT_NONE("admin.doctor.content.none", "no storage was read, so a backup has nowhere to go"),
    DOCTOR_CONTENT_READ("admin.doctor.content.read", "<count> read"),
    DOCTOR_WINDOWS_NONE("admin.doctor.windows.none", "no menu file was read, so no menu can open"),
    DOCTOR_WINDOWS_READ("admin.doctor.windows.read", "<count> read"),
    DOCTOR_PLACEHOLDERS_PUBLISHED("admin.doctor.placeholders.published", "published"),
    DOCTOR_PLACEHOLDERS_ABSENT(
            "admin.doctor.placeholders.absent",
            "PlaceholderAPI is not on this server, so our placeholders show nothing; the rest works");
    public static final String DOCTOR_CHECKS = "admin.doctor.check";

    private final String path;
    private final String defaultTemplate;

    Keys(String path, String defaultTemplate) {
        this.path = path;
        this.defaultTemplate = defaultTemplate;
    }

    @Override
    public String path() {
        return path;
    }

    @Override
    public String defaultTemplate() {
        return defaultTemplate;
    }
}
