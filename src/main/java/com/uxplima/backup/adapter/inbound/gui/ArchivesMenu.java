package com.uxplima.backup.adapter.inbound.gui;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.bukkit.entity.Player;

import com.uxplima.backup.adapter.inbound.command.Formats;
import com.uxplima.backup.application.VerifyArchive;
import com.uxplima.backup.application.message.Keys;
import com.uxplima.backup.application.port.RunHistory;
import com.uxplima.backup.application.port.VerifyReport;
import com.uxplima.backup.domain.RunRecord;
import com.uxplima.backup.domain.RunState;
import com.uxplima.uxmlib.menu.binding.MenuBindings;
import com.uxplima.uxmlib.menu.runtime.MenuActionContext;
import com.uxplima.uxmlib.menu.runtime.MenuContext;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;

public final class ArchivesMenu {

    public static final String MENU = "archives";

    public static final String VERIFY_NODE = "uxmbackup.verify";

    private static final String SOURCE_RUNS = "backup:runs";

    private static final String CONDITION_EMPTY = "backup:nothing-yet";
    private static final String CONDITION_MAY_VERIFY = "backup:may-verify";

    private static final String ACTION_VERIFY = "backup:verify";
    private static final String ACTION_REFUSE = "backup:refuse";

    private static final String PLACEHOLDER_ID = "run";
    private static final String PLACEHOLDER_TITLE_ID = "id";
    private static final String PLACEHOLDER_ICON = "run_icon";
    private static final String PLACEHOLDER_BLOCK = "run_block";
    private static final String PLACEHOLDER_STATE = "run_state";
    private static final String PLACEHOLDER_SET = "set";
    private static final String PLACEHOLDER_SIZE = "size";
    private static final String PLACEHOLDER_WHEN = "when";
    private static final String PLACEHOLDER_STORAGES = "storages";

    private static final String ICON = "icon-";

    private static final String RECENT = "recent";

    private static final int DEFAULT_RECENT = 112;

    private static final String BLOCK_ARCHIVE = "archive";

    private static final String BLOCK_RUNNING = "running";

    private static final String NO_STORAGES = "-";

    private volatile boolean nothingYet = true;

    private final Windows windows;
    private final Messages messages;
    private final RunHistory history;
    private final VerifyArchive verify;
    private final Scheduler scheduler;

    public ArchivesMenu(
            MenuBindings bindings,
            Windows windows,
            Messages messages,
            RunHistory history,
            VerifyArchive verify,
            Scheduler scheduler) {
        this.windows = Objects.requireNonNull(windows, "windows");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.history = Objects.requireNonNull(history, "history");
        this.verify = Objects.requireNonNull(verify, "verify");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        Objects.requireNonNull(bindings, "bindings");

        bindings.list(SOURCE_RUNS, this::runs);
        bindings.condition(CONDITION_EMPTY, (context, args) -> nothingYet);
        bindings.condition(
                CONDITION_MAY_VERIFY, (context, args) -> context.viewer().hasPermission(VERIFY_NODE));
        bindings.action(ACTION_VERIFY, this::check);
        bindings.action(ACTION_REFUSE, this::refuse);
        bindings.placeholder(PLACEHOLDER_ID, context -> run(context).id().value());
        bindings.placeholder(PLACEHOLDER_TITLE_ID, context -> run(context).id().value());
        bindings.placeholder(PLACEHOLDER_ICON, context -> local(context, ICON + block(context)));
        bindings.placeholder(PLACEHOLDER_BLOCK, ArchivesMenu::block);
        bindings.placeholder(PLACEHOLDER_STATE, ArchivesMenu::state);
        bindings.placeholder(PLACEHOLDER_SET, context -> run(context).set().value());
        bindings.placeholder(
                PLACEHOLDER_SIZE, context -> Formats.size(run(context).bytes()));
        bindings.placeholder(
                PLACEHOLDER_WHEN, context -> Formats.when(run(context).startedAt()));
        bindings.placeholder(PLACEHOLDER_STORAGES, ArchivesMenu::storagesOf);
    }

    public void open(Player player) {
        Objects.requireNonNull(player, "player");
        windows.open(player, MENU, null);
    }

    private List<RunRecord> runs(MenuContext context) {
        List<RunRecord> found = history.recent(recent(context));
        this.nothingYet = found.isEmpty();
        return found;
    }

    private static int recent(MenuContext context) {
        try {
            return Math.max(1, Integer.parseInt(local(context, RECENT).trim()));
        } catch (NumberFormatException notANumber) {
            return DEFAULT_RECENT;
        }
    }

    private void check(MenuActionContext context) {
        Player player = context.player();
        RunRecord record = run(context.context());
        messages.send(
                player, Keys.VERIFY_RUNNING, Text.placeholder("id", record.id().value()));
        scheduler.async(() -> {
            Optional<VerifyReport> report = verify.of(record.id());
            if (report.isEmpty()) {
                messages.send(
                        player,
                        Keys.INFO_NOT_FOUND,
                        Text.placeholder("id", record.id().value()));
                return;
            }
            answer(player, report.get());
        });
    }

    private void answer(Player player, VerifyReport report) {
        if (report.isWhole()) {
            messages.send(
                    player,
                    Keys.VERIFY_WHOLE,
                    Text.placeholder("id", report.id().value()),
                    Text.placeholder("checked", String.valueOf(report.checked())));
            return;
        }
        messages.send(
                player,
                Keys.VERIFY_BROKEN,
                Text.placeholder("id", report.id().value()),
                Text.placeholder("missing", String.valueOf(report.missing().size())),
                Text.placeholder("damaged", String.valueOf(report.damaged().size())));
    }

    private void refuse(MenuActionContext context) {
        messages.send(context.player(), Keys.NO_PERMISSION);
    }

    private static String block(MenuContext context) {
        return run(context).state() == RunState.RUNNING ? BLOCK_RUNNING : BLOCK_ARCHIVE;
    }

    private static String state(MenuContext context) {
        return switch (run(context).state()) {
            case DONE -> "done";
            case PARTIAL -> "partial";
            case RUNNING -> "running";
            default -> "failed";
        };
    }

    private static String storagesOf(MenuContext context) {
        RunRecord run = run(context);
        if (run.storages().isEmpty()) {
            return NO_STORAGES;
        }
        StringBuilder out = new StringBuilder();
        run.storages().forEach(storage -> out.append(out.isEmpty() ? "" : ", ").append(storage.value()));
        return out.toString();
    }

    private static String local(MenuContext context, String name) {
        return context.localPlaceholders().getOrDefault(name, "");
    }

    private static RunRecord run(MenuContext context) {
        return context.entry(RunRecord.class);
    }
}
