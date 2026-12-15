package com.uxplima.backup.adapter.inbound.schedule;

import java.time.Duration;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import com.uxplima.backup.adapter.outbound.DiscordNotifier;
import com.uxplima.backup.adapter.outbound.PluginSettings;
import com.uxplima.backup.application.PruneStorages;
import com.uxplima.backup.application.RunBackup;
import com.uxplima.backup.application.StorageTally;
import com.uxplima.backup.domain.BackupSet;
import com.uxplima.backup.domain.RunRecord;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.scheduler.TaskHandle;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

public final class Schedules {

    private static final Duration TICK = Duration.ofSeconds(30);

    private final PluginSettings settings;
    private final Scheduler scheduler;
    private final RunBackup runBackup;
    private final PruneStorages prune;
    private final StorageTally tally;
    private final DiscordNotifier discord;
    private final Logger logger;
    private final Map<String, ZonedDateTime> due = new ConcurrentHashMap<>();

    private @Nullable TaskHandle timer;

    public Schedules(
            PluginSettings settings,
            Scheduler scheduler,
            RunBackup runBackup,
            PruneStorages prune,
            StorageTally tally,
            DiscordNotifier discord,
            Logger logger) {
        this.settings = Objects.requireNonNull(settings, "settings");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.runBackup = Objects.requireNonNull(runBackup, "runBackup");
        this.prune = Objects.requireNonNull(prune, "prune");
        this.tally = Objects.requireNonNull(tally, "tally");
        this.discord = Objects.requireNonNull(discord, "discord");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    public void start() {
        plan();
        timer = scheduler.asyncTimer(TICK, TICK, handle -> tick());
    }

    public void stop() {
        if (timer != null) {
            timer.cancel();
            timer = null;
        }
    }

    public void plan() {
        ZonedDateTime now = ZonedDateTime.now(ZoneId.systemDefault());
        due.clear();
        for (BackupSet set : settings.current().sets()) {
            if (!set.isScheduled()) {
                continue;
            }
            Optional<ZonedDateTime> next = set.schedule().nextAfter(now);
            if (next.isEmpty()) {
                logger.warn(
                        "The set {} has a schedule that never comes round: {}",
                        set.name(),
                        set.schedule().written());
                continue;
            }
            due.put(set.name().value(), next.get());
            logger.info("The set {} is next due at {}.", set.name(), next.get());
        }
    }

    private void tick() {
        ZonedDateTime now = ZonedDateTime.now(ZoneId.systemDefault());
        for (BackupSet set : settings.current().sets()) {
            ZonedDateTime when = due.get(set.name().value());
            if (when == null || now.isBefore(when)) {
                continue;
            }
            set.schedule().nextAfter(now).ifPresent(next -> due.put(set.name().value(), next));
            run(set);
        }
        tally.refresh();
    }

    private void run(BackupSet set) {
        try {
            RunRecord record = runBackup.run(set);
            discord.report(record);
            prune.all();
        } catch (RuntimeException failed) {
            logger.error("The scheduled run of {} failed", set.name(), failed);
        }
    }
}
