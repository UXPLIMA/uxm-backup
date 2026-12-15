package com.uxplima.backup.domain;

import java.time.Duration;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

public sealed interface Schedule {

    Pattern SPACES = Pattern.compile("\\s+");

    Pattern COMMAS = Pattern.compile(",");

    List<Integer> LOWEST = List.of(0, 0, 1, 1, 0);

    List<Integer> HIGHEST = List.of(59, 23, 31, 12, 7);

    record Never() implements Schedule {

        @Override
        public Optional<ZonedDateTime> nextAfter(ZonedDateTime from) {
            return Optional.empty();
        }

        @Override
        public String written() {
            return "";
        }
    }

    record Every(Duration period) implements Schedule {

        public Every {
            Objects.requireNonNull(period, "period");
            if (period.toMinutes() < 1) {
                throw new IllegalArgumentException("a period is at least one minute, got: " + period);
            }
        }

        @Override
        public Optional<ZonedDateTime> nextAfter(ZonedDateTime from) {
            return Optional.of(from.plus(period));
        }

        @Override
        public String written() {
            long minutes = period.toMinutes();
            if (minutes % (60 * 24) == 0) {
                return (minutes / (60 * 24)) + "d";
            }
            if (minutes % 60 == 0) {
                return (minutes / 60) + "h";
            }
            return minutes + "m";
        }
    }

    record Cron(List<Field> fields, String written) implements Schedule {

        public Cron {
            fields = List.copyOf(Objects.requireNonNull(fields, "fields"));
            Objects.requireNonNull(written, "written");
            if (fields.size() != 5) {
                throw new IllegalArgumentException("a cron expression has five fields, got: " + fields.size());
            }
        }

        @Override
        public Optional<ZonedDateTime> nextAfter(ZonedDateTime from) {
            ZonedDateTime at = from.truncatedTo(ChronoUnit.MINUTES).plusMinutes(1);
            ZonedDateTime limit = from.plusYears(1);
            while (at.isBefore(limit)) {
                if (matches(at)) {
                    return Optional.of(at);
                }
                at = at.plusMinutes(1);
            }
            return Optional.empty();
        }

        private boolean matches(ZonedDateTime at) {
            return fields.get(0).matches(at.getMinute())
                    && fields.get(1).matches(at.getHour())
                    && fields.get(2).matches(at.getDayOfMonth())
                    && fields.get(3).matches(at.getMonthValue())
                    && (fields.get(4).matches(at.getDayOfWeek().getValue())
                            || (at.getDayOfWeek().getValue() == 7
                                    && fields.get(4).matches(0)));
        }
    }

    record Field(boolean any, List<int[]> ranges, int step) {

        public Field {
            ranges = List.copyOf(Objects.requireNonNull(ranges, "ranges"));
        }

        boolean matches(int value) {
            if (any) {
                return step <= 1 || value % step == 0;
            }
            for (int[] range : ranges) {
                if (value >= range[0] && value <= range[1] && (step <= 1 || (value - range[0]) % step == 0)) {
                    return true;
                }
            }
            return false;
        }
    }

    Optional<ZonedDateTime> nextAfter(ZonedDateTime from);

    String written();

    static Schedule of(String written) {
        Objects.requireNonNull(written, "written");
        String value = written.trim();
        if (value.isEmpty() || "never".equalsIgnoreCase(value)) {
            return new Never();
        }
        String[] words = SPACES.split(value, -1);
        if (words.length == 5) {
            List<Field> fields = new ArrayList<>();
            for (int index = 0; index < words.length; index++) {
                fields.add(fieldOf(words[index], LOWEST.get(index), HIGHEST.get(index)));
            }
            return new Cron(fields, value);
        }
        return new Every(periodOf(value));
    }

    private static Field fieldOf(String word, int lowest, int highest) {
        String value = word.toLowerCase(Locale.ROOT);
        int step = 1;
        int slash = value.indexOf('/');
        if (slash >= 0) {
            step = Integer.parseInt(value.substring(slash + 1));
            value = value.substring(0, slash);
            if (step < 1) {
                throw new IllegalArgumentException("a step is at least one, got: " + word);
            }
        }
        if ("*".equals(value)) {
            return step <= 1
                    ? new Field(true, List.of(), step)
                    : new Field(false, List.of(new int[] {lowest, highest}), step);
        }
        List<int[]> ranges = new ArrayList<>();
        for (String part : COMMAS.split(value, -1)) {
            int dash = part.indexOf('-');
            if (dash > 0) {
                ranges.add(
                        new int[] {Integer.parseInt(part.substring(0, dash)), Integer.parseInt(part.substring(dash + 1))
                        });
            } else {
                int one = Integer.parseInt(part);
                ranges.add(new int[] {one, one});
            }
        }
        return new Field(false, ranges, step);
    }

    private static Duration periodOf(String value) {
        char unit = value.charAt(value.length() - 1);
        long amount = Long.parseLong(value.substring(0, value.length() - 1).trim());
        return switch (Character.toLowerCase(unit)) {
            case 'm' -> Duration.ofMinutes(amount);
            case 'h' -> Duration.ofHours(amount);
            case 'd' -> Duration.ofDays(amount);
            default ->
                throw new IllegalArgumentException(
                        "a period is written as 30m, 6h or 1d, and this is not one: " + value);
        };
    }
}
