package com.uxplima.backup.adapter.inbound.command;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.jspecify.annotations.Nullable;

public final class Formats {

    private static final DateTimeFormatter WHEN =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.ROOT).withZone(ZoneId.systemDefault());

    private Formats() {}

    public static String size(long bytes) {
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

    public static String when(@Nullable Instant at) {
        return at == null ? "-" : WHEN.format(at);
    }

    public static String took(@Nullable Duration duration) {
        if (duration == null) {
            return "-";
        }
        if (duration.toMinutes() < 1) {
            return duration.toSeconds() + "s";
        }
        return duration.toMinutes() + "m " + duration.toSecondsPart() + "s";
    }
}
