package com.uxplima.backup.adapter.outbound;

import java.time.Duration;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

import com.uxplima.backup.application.port.Progress;
import com.uxplima.backup.domain.BackupId;
import org.slf4j.Logger;

public final class ConsoleProgress implements Progress {

    private final Logger logger;
    private final Duration between;
    private final Consumer<Line> alsoTo;
    private final Map<String, Run> running = new ConcurrentHashMap<>();

    public record Line(BackupId id, long doneBytes, long estimatedBytes, int percent) {}

    public ConsoleProgress(Logger logger, Duration between, Consumer<Line> alsoTo) {
        this.logger = Objects.requireNonNull(logger, "logger");
        this.between = Objects.requireNonNull(between, "between");
        this.alsoTo = Objects.requireNonNull(alsoTo, "alsoTo");
    }

    @Override
    public void started(BackupId id, long estimatedBytes) {
        running.put(id.value(), new Run(estimatedBytes));
        logger.info("Backup {} started, about {} to write.", id, megabytes(estimatedBytes));
    }

    @Override
    public void advanced(BackupId id, long doneBytes) {
        Run run = running.get(id.value());
        if (run == null) {
            return;
        }
        long now = System.nanoTime();
        long last = run.lastSaid.get();
        if (now - last < between.toNanos() || !run.lastSaid.compareAndSet(last, now)) {
            return;
        }
        int percent = run.estimated <= 0 ? 0 : (int) Math.min(99L, doneBytes * 100L / run.estimated);
        logger.info("Backup {}: {} of about {} ({}%).", id, megabytes(doneBytes), megabytes(run.estimated), percent);
        alsoTo.accept(new Line(id, doneBytes, run.estimated, percent));
    }

    @Override
    public void finished(BackupId id, boolean success, String detail) {
        running.remove(id.value());
        if (success) {
            logger.info("Backup {} finished: {}", id, detail);
        } else {
            logger.warn("Backup {}: {}", id, detail);
        }
    }

    private static String megabytes(long bytes) {
        return (bytes / (1024 * 1024)) + " MB";
    }

    private static final class Run {

        private final long estimated;
        private final AtomicLong lastSaid = new AtomicLong();

        private Run(long estimated) {
            this.estimated = estimated;
        }
    }
}
