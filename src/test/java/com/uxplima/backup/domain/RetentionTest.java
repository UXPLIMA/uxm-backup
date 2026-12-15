package com.uxplima.backup.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

class RetentionTest {

    private static final Instant NOW = Instant.parse("2030-06-01T04:00:00Z");

    private static ArchiveInfo archive(int daysAgo, long bytes) {
        return new ArchiveInfo(new BackupId("full-" + daysAgo), bytes, NOW.minus(Duration.ofDays(daysAgo)));
    }

    private static List<String> removed(Retention retention, List<ArchiveInfo> present) {
        return retention.toRemove(present, NOW).stream()
                .map(a -> a.id().value())
                .toList();
    }

    @Test
    void theCountKeepsTheNewestArchives() {
        List<ArchiveInfo> present = List.of(archive(3, 1), archive(1, 1), archive(2, 1), archive(4, 1));

        assertThat(removed(new Retention(2, 0, 0), present)).containsExactly("full-3", "full-4");
    }

    @Test
    void theSizeRemovesWhatPushesTheTotalOver() {
        List<ArchiveInfo> present = List.of(archive(1, 400), archive(2, 400), archive(3, 400));

        assertThat(removed(new Retention(0, 1000, 0), present)).containsExactly("full-3");
    }

    @Test
    void theAgeRemovesArchivesOlderThanTheLimit() {
        List<ArchiveInfo> present = List.of(archive(1, 1), archive(30, 1), archive(31, 1));

        assertThat(removed(new Retention(0, 0, 30), present)).containsExactly("full-31");
    }

    @Test
    void theNewestArchiveIsKeptEvenWhenEveryRuleWouldRemoveIt() {
        List<ArchiveInfo> present = List.of(archive(90, 5000), archive(100, 5000));

        assertThat(removed(new Retention(1, 10, 30), present)).containsExactly("full-100");
    }

    @Test
    void zeroMeansOffNotKeepNone() {
        List<ArchiveInfo> present = List.of(archive(1, 1), archive(400, 1_000_000));

        assertThat(removed(Retention.KEEP_EVERYTHING, present)).isEmpty();
    }

    @Test
    void aNegativeLimitIsRefused() {
        assertThatThrownBy(() -> new Retention(-1, 0, 0)).isInstanceOf(IllegalArgumentException.class);
    }
}
