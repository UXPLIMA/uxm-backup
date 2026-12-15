package com.uxplima.backup.adapter.outbound;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import com.uxplima.backup.adapter.inbound.command.Formats;
import com.uxplima.backup.application.StorageTally;
import com.uxplima.backup.application.port.RunHistory;
import com.uxplima.backup.domain.BackupSet;
import com.uxplima.backup.domain.RunRecord;
import com.uxplima.uxmlib.hook.placeholder.PlaceholderExpansions;
import com.uxplima.uxmlib.hook.placeholder.PlaceholderProvider;
import com.uxplima.uxmlib.hook.placeholder.PlaceholderRegistry;
import org.jspecify.annotations.Nullable;

public final class BackupPlaceholders {

    public static final String IDENTIFIER = "uxmbackup";

    private static final String AUTHOR = "UXPLIMA";

    private final RunHistory history;
    private final StorageTally counts;
    private final PluginSettings settings;

    public BackupPlaceholders(RunHistory history, StorageTally counts, PluginSettings settings) {
        this.history = Objects.requireNonNull(history, "history");
        this.counts = Objects.requireNonNull(counts, "counts");
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    public Optional<Runnable> register(String version) {
        Objects.requireNonNull(version, "version");
        PlaceholderRegistry registry = new PlaceholderRegistry();
        for (Placeholder placeholder : Placeholder.values()) {
            registry.register(placeholder.suffix, placeholder.provider(this));
        }
        return PlaceholderExpansions.registered(IDENTIFIER, registry, AUTHOR, version);
    }

    private enum Placeholder {
        LAST_RUN("last_run"),
        LAST_RESULT("last_result"),
        LAST_SIZE("last_size"),
        NEXT_RUN("next_run"),
        TOTAL_SIZE("total_size"),
        TOTAL_COUNT("total_count");

        private final String suffix;

        Placeholder(String suffix) {
            this.suffix = suffix;
        }

        private PlaceholderProvider provider(BackupPlaceholders owner) {
            return (player, params) -> owner.answer(this);
        }
    }

    private @Nullable String answer(Placeholder placeholder) {
        List<RunRecord> recent = history.recent(1);
        Optional<RunRecord> last = recent.isEmpty() ? Optional.empty() : Optional.of(recent.get(0));

        return switch (placeholder) {
            case LAST_RUN -> last.map(run -> Formats.when(run.startedAt())).orElse("");
            case LAST_RESULT ->
                last.map(run -> run.state().name().toLowerCase(Locale.ROOT)).orElse("");
            case LAST_SIZE -> last.map(run -> Formats.size(run.bytes())).orElse("");
            case NEXT_RUN -> nextRun();
            case TOTAL_SIZE -> Formats.size(counts.totalBytes());
            case TOTAL_COUNT -> String.valueOf(counts.totalCount());
        };
    }

    private String nextRun() {
        ZonedDateTime now = ZonedDateTime.now(ZoneId.systemDefault());
        Optional<ZonedDateTime> soonest = Optional.empty();
        for (BackupSet set : settings.current().sets()) {
            Optional<ZonedDateTime> next = set.schedule().nextAfter(now);
            if (next.isPresent() && (soonest.isEmpty() || next.get().isBefore(soonest.get()))) {
                soonest = next;
            }
        }
        return soonest.map(at -> Formats.when(Instant.from(at))).orElse("");
    }
}
