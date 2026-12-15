package com.uxplima.backup.adapter.outbound;

import java.time.Duration;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Supplier;

import com.uxplima.backup.domain.RunRecord;
import com.uxplima.backup.domain.RunState;
import com.uxplima.uxmlib.discord.DiscordEmbed;
import com.uxplima.uxmlib.discord.DiscordWebhook;
import org.slf4j.Logger;

public final class DiscordNotifier {

    public record Settings(String webhookUrl, boolean onSuccess, boolean onFailure) {

        public Settings {
            Objects.requireNonNull(webhookUrl, "webhookUrl");
        }

        public boolean isOn() {
            return !webhookUrl.isBlank();
        }
    }

    private static final int GREEN = 0x63d297;
    private static final int RED = 0xe8798a;
    private static final int AMBER = 0xf0c987;

    private final Supplier<Settings> settings;
    private final Logger logger;

    public DiscordNotifier(Supplier<Settings> settings, Logger logger) {
        this.settings = Objects.requireNonNull(settings, "settings");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    @SuppressWarnings("FutureReturnValueIgnored")
    public void report(RunRecord run) {
        Objects.requireNonNull(run, "run");
        Settings now = settings.get();
        boolean succeeded = run.state() == RunState.DONE;
        if (!now.isOn() || (succeeded ? !now.onSuccess() : !now.onFailure())) {
            return;
        }
        try {
            DiscordEmbed embed = DiscordEmbed.builder()
                    .title(run.set().value() + " " + run.state().name().toLowerCase(Locale.ROOT))
                    .description(
                            "Archive: " + run.id(),
                            "Size: " + (run.bytes() / (1024 * 1024)) + " MB",
                            "Took: " + took(run),
                            "Stored: "
                                    + (run.storages().isEmpty()
                                            ? "nowhere"
                                            : run.storages().toString()),
                            run.detail() == null ? "" : "Detail: " + run.detail())
                    .color(colorOf(run.state()))
                    .build();
            new DiscordWebhook(now.webhookUrl()).sendEmbed(embed).whenComplete((status, failed) -> {
                if (failed != null) {
                    logger.warn("Cannot reach the Discord webhook: {}", failed.getMessage());
                }
            });
        } catch (RuntimeException cannotSend) {
            logger.warn("Cannot send the Discord message: {}", cannotSend.getMessage());
        }
    }

    private static String took(RunRecord run) {
        Duration took = run.took();
        return took == null ? "unknown" : took.toMinutes() + "m " + took.toSecondsPart() + "s";
    }

    private static int colorOf(RunState state) {
        return switch (state) {
            case DONE -> GREEN;
            case PARTIAL -> AMBER;
            default -> RED;
        };
    }
}
