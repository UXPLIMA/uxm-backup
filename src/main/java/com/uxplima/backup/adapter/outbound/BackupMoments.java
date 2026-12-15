package com.uxplima.backup.adapter.outbound;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;

import org.bukkit.Server;
import org.bukkit.entity.Player;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import com.uxplima.backup.application.port.RunMoments;
import com.uxplima.backup.domain.RunRecord;
import com.uxplima.backup.domain.RunState;
import com.uxplima.backup.domain.StorageId;
import com.uxplima.uxmlib.condition.ItemStore;
import com.uxplima.uxmlib.condition.OperandResolver;
import com.uxplima.uxmlib.condition.Wallet;
import com.uxplima.uxmlib.condition.action.ActionContext;
import com.uxplima.uxmlib.condition.action.ActionCostException;
import com.uxplima.uxmlib.condition.action.ActionList;
import com.uxplima.uxmlib.condition.action.CommandSink;
import com.uxplima.uxmlib.hook.PlaceholderApi;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.text.message.MessageKey;
import com.uxplima.uxmlib.text.message.Messages;
import com.uxplima.uxmlib.text.style.Styler;
import org.jspecify.annotations.Nullable;

public final class BackupMoments implements RunMoments {

    private static final String KEY_MARK = "@";

    private static final String BROADCAST = "[broadcast]";

    private final Server server;
    private final Scheduler scheduler;
    private final Messages messages;
    private final Supplier<Lists> lists;
    private final Consumer<String> console;
    private final Styler styler;

    public BackupMoments(Server server, Scheduler scheduler, Messages messages, Supplier<Lists> lists, Styler styler) {
        this(
                server,
                scheduler,
                messages,
                lists,
                line -> server.dispatchCommand(server.getConsoleSender(), line),
                styler);
    }

    public BackupMoments(
            Server server,
            Scheduler scheduler,
            Messages messages,
            Supplier<Lists> lists,
            Consumer<String> console,
            Styler styler) {
        this.server = Objects.requireNonNull(server, "server");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.lists = Objects.requireNonNull(lists, "lists");
        this.console = Objects.requireNonNull(console, "console");
        this.styler = Objects.requireNonNull(styler, "styler");
    }

    @Override
    public void started(RunRecord run) {
        Objects.requireNonNull(run, "run");
        fire(lists.get().started(), run);
    }

    @Override
    public void finished(RunRecord run) {
        Objects.requireNonNull(run, "run");
        fire(lists.get().forState(run.state()), run);
    }

    private void fire(List<String> lines, RunRecord run) {
        if (lines.isEmpty()) {
            return;
        }
        scheduler.global(() -> fireOnTheServerThread(lines, run));
    }

    private void fireOnTheServerThread(List<String> lines, RunRecord run) {
        Map<String, String> values = valuesOf(run);
        TagResolver[] resolvers = resolversOf(values);
        for (String line : lines) {
            if (namesAKey(line) && reachesEverybody(line)) {
                for (Player viewer : server.getOnlinePlayers()) {
                    runOne(withValues(line, values), context(viewer, viewer, resolvers));
                }
                continue;
            }
            runOne(withValues(line, values), context(everybody(), server.getConsoleSender(), resolvers));
        }
    }

    private void runOne(String line, ActionContext context) {
        try {
            ActionList.parse(List.of(line)).run(context);
        } catch (IllegalArgumentException unreadable) {
            server.getLogger()
                    .warning("This line of a backup moment cannot be read, so it did nothing: " + line + " ("
                            + unreadable.getMessage() + ")");
        } catch (ActionCostException unaffordable) {
            server.getLogger()
                    .fine("This line of a backup moment asked for a cost the player could not pay: " + line + " ("
                            + unaffordable.getMessage() + ")");
        }
    }

    private Audience everybody() {
        return Audience.audience(server.getOnlinePlayers());
    }

    private ActionContext context(Audience room, Audience reader, TagResolver... values) {
        return ActionContext.builder(OperandResolver.ofBiFunction(BackupMoments::resolveForNobody))
                .style(line -> styler.tokens(line, messages.localeOf(reader)))
                .words(path ->
                        MiniMessage.miniMessage().serialize(messages.render(reader, MessageKey.of(path, path), values)))
                .perReader(
                        (each, path) -> MiniMessage.miniMessage()
                                .serialize(messages.render(each, MessageKey.of(path, path), values)),
                        (each, line) -> styler.tokens(line, messages.localeOf(each)))
                .target(room)
                .broadcast(room)
                .consoleSink(console::accept)
                .barShown((shownTo, shownBar) -> {})
                .playerSink(CommandSink.unwired("[player]", "playerSink"))
                .wallet(Wallet.empty())
                .itemStore(ItemStore.empty())
                .later((delay, task) -> scheduler.globalLater(delay, task))
                .build();
    }

    private static String withValues(String line, Map<String, String> values) {
        String filled = line;
        for (Map.Entry<String, String> value : values.entrySet()) {
            filled = filled.replace("<" + value.getKey() + ">", value.getValue());
        }
        return filled;
    }

    private static String resolveForNobody(@Nullable Player player, String template) {
        return player == null ? template : PlaceholderApi.apply(player, template);
    }

    private static boolean namesAKey(String line) {
        int close = line.indexOf(']');
        return close >= 0 && line.substring(close + 1).strip().startsWith(KEY_MARK);
    }

    private static boolean reachesEverybody(String line) {
        int close = line.indexOf(']');
        return close >= 0 && line.substring(0, close + 1).strip().equals(BROADCAST);
    }

    private Map<String, String> valuesOf(RunRecord run) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("set", run.set().value());
        values.put(
                "state",
                PlainTextComponentSerializer.plainText()
                        .serialize(messages.render(Audience.empty(), BackupWords.of(run.state()))));
        values.put("bytes", Long.toString(run.bytes()));
        values.put("size", readableSize(run.bytes()));
        values.put("duration", readableDuration(run));
        values.put("detail", run.detail() == null ? "" : run.detail());
        values.put("storages", storages(run));
        return values;
    }

    private static TagResolver[] resolversOf(Map<String, String> values) {
        return values.entrySet().stream()
                .map(value -> (TagResolver) Placeholder.unparsed(value.getKey(), value.getValue()))
                .toArray(TagResolver[]::new);
    }

    private static String storages(RunRecord run) {
        return run.storages().stream()
                .map(StorageId::value)
                .reduce((a, b) -> a + ", " + b)
                .orElse("");
    }

    private static String readableDuration(RunRecord run) {
        if (run.endedAt() == null) {
            return "0s";
        }
        Duration span = Duration.between(run.startedAt(), run.endedAt());
        long seconds = Math.max(0L, span.toSeconds());
        if (seconds < 60) {
            return seconds + "s";
        }
        return (seconds / 60) + "m" + (seconds % 60 == 0 ? "" : " " + (seconds % 60) + "s");
    }

    private static String readableSize(long bytes) {
        if (bytes < 1024L) {
            return bytes + " B";
        }
        if (bytes < 1024L * 1024L) {
            return (bytes / 1024L) + " KB";
        }
        if (bytes < 1024L * 1024L * 1024L) {
            return (bytes / (1024L * 1024L)) + " MB";
        }
        return String.format(Locale.ROOT, "%.1f GB", bytes / (1024.0 * 1024.0 * 1024.0));
    }

    public record Lists(
            List<String> started, List<String> done, List<String> partial, List<String> failed, List<String> refused) {

        public Lists {
            started = List.copyOf(Objects.requireNonNull(started, "started"));
            done = List.copyOf(Objects.requireNonNull(done, "done"));
            partial = List.copyOf(Objects.requireNonNull(partial, "partial"));
            failed = List.copyOf(Objects.requireNonNull(failed, "failed"));
            refused = List.copyOf(Objects.requireNonNull(refused, "refused"));
        }

        public static Lists none() {
            return new Lists(List.of(), List.of(), List.of(), List.of(), List.of());
        }

        public List<String> forState(RunState state) {
            return switch (state) {
                case DONE -> done;
                case PARTIAL -> partial;
                case FAILED -> failed;
                case REFUSED -> refused;
                case RUNNING -> started;
            };
        }
    }
}
