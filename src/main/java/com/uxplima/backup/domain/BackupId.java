package com.uxplima.backup.domain;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public record BackupId(String value) implements Comparable<BackupId> {

    private static final Pattern SHAPE = Pattern.compile("[a-z0-9][a-z0-9-]{0,63}");
    private static final Pattern STAMPED = Pattern.compile("(\\d{4}-\\d{2}-\\d{2}-\\d{6})\\z");
    private static final DateTimeFormatter STAMP =
            DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss", Locale.ROOT).withZone(ZoneOffset.UTC);

    public BackupId {
        Objects.requireNonNull(value, "value");
        if (!SHAPE.matcher(value).matches()) {
            throw new IllegalArgumentException("a backup id holds lower-case letters, digits and hyphens: " + value);
        }
    }

    public static Optional<BackupId> parse(String text) {
        Objects.requireNonNull(text, "text");
        return SHAPE.matcher(text).matches() ? Optional.of(new BackupId(text)) : Optional.empty();
    }

    public static BackupId of(SetName set, Instant at) {
        Objects.requireNonNull(set, "set");
        Objects.requireNonNull(at, "at");
        return new BackupId(set.value() + "-" + STAMP.format(at));
    }

    public static Optional<BackupId> ofFileName(String fileName) {
        Objects.requireNonNull(fileName, "fileName");
        if (!fileName.endsWith(".zip")) {
            return Optional.empty();
        }
        String value = fileName.substring(0, fileName.length() - ".zip".length());
        return SHAPE.matcher(value).matches() ? Optional.of(new BackupId(value)) : Optional.empty();
    }

    public Optional<Instant> at() {
        Matcher stamped = STAMPED.matcher(value);
        if (!stamped.find()) {
            return Optional.empty();
        }
        try {
            return Optional.of(LocalDateTime.parse(stamped.group(1), STAMP).toInstant(ZoneOffset.UTC));
        } catch (RuntimeException unreadable) {
            return Optional.empty();
        }
    }

    public String fileName() {
        return value + ".zip";
    }

    @Override
    public int compareTo(BackupId other) {
        return value.compareTo(other.value);
    }

    @Override
    public String toString() {
        return value;
    }
}
