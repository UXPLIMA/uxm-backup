package com.uxplima.backup.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.ZoneOffset;
import java.time.ZonedDateTime;

import org.junit.jupiter.api.Test;

class ScheduleTest {

    private static final ZonedDateTime MONDAY_NOON = ZonedDateTime.of(2030, 1, 7, 12, 0, 0, 0, ZoneOffset.UTC);

    private static ZonedDateTime next(String written, ZonedDateTime from) {
        return Schedule.of(written).nextAfter(from).orElseThrow();
    }

    @Test
    void anEmptyScheduleNeverRuns() {
        assertThat(Schedule.of("").nextAfter(MONDAY_NOON)).isEmpty();
        assertThat(Schedule.of("never").nextAfter(MONDAY_NOON)).isEmpty();
    }

    @Test
    void aPeriodCountsFromTheLastRunAndReadsBackAsWritten() {
        assertThat(next("6h", MONDAY_NOON)).isEqualTo(MONDAY_NOON.plusHours(6));
        assertThat(Schedule.of("90m").written()).isEqualTo("90m");
        assertThat(Schedule.of("24h").written()).isEqualTo("1d");
    }

    @Test
    void aPeriodShorterThanAMinuteOrWithoutAUnitIsRefused() {
        assertThatThrownBy(() -> Schedule.of("0m")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Schedule.of("6w")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void everyNightAtFourIsTheNextFourOClock() {
        assertThat(next("0 4 * * *", MONDAY_NOON)).isEqualTo(MONDAY_NOON.plusHours(16));
        assertThat(next("0 4 * * *", MONDAY_NOON.withHour(3))).isEqualTo(MONDAY_NOON.withHour(4));
    }

    @Test
    void aStepInTheMinutesCountsFromTheHour() {
        assertThat(next("*/15 * * * *", MONDAY_NOON.withMinute(16))).isEqualTo(MONDAY_NOON.withMinute(30));
    }

    @Test
    void sundayIsZeroOrSeven() {
        ZonedDateTime sunday = MONDAY_NOON.plusDays(6).withHour(3);

        assertThat(next("0 3 * * 0", MONDAY_NOON)).isEqualTo(sunday);
        assertThat(next("0 3 * * 7", MONDAY_NOON)).isEqualTo(sunday);
    }

    @Test
    void rangesAndListsAreRead() {
        assertThat(next("30 2 * * 1-5", MONDAY_NOON))
                .isEqualTo(MONDAY_NOON.plusDays(1).withHour(2).withMinute(30));
        assertThat(next("0 6,18 * * *", MONDAY_NOON)).isEqualTo(MONDAY_NOON.withHour(18));
    }

    @Test
    void aStepInTheDaysAndMonthsCountsFromTheFirst() {
        assertThat(next("0 4 */2 * *", MONDAY_NOON))
                .isEqualTo(MONDAY_NOON.plusDays(2).withHour(4));
        assertThat(next("0 0 1 */3 *", MONDAY_NOON))
                .isEqualTo(ZonedDateTime.of(2030, 4, 1, 0, 0, 0, 0, ZoneOffset.UTC));
    }
}
