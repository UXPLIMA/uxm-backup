package com.uxplima.backup.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

class ExcludesTest {

    @Test
    void aFolderNameLeavesOutTheFolderAndEverythingUnderIt() {
        Excludes logs = Excludes.of(List.of("logs"));

        assertThat(logs.excludes("logs")).isTrue();
        assertThat(logs.excludes("logs/latest.log")).isTrue();
        assertThat(logs.excludes("logsheet.txt")).isFalse();
        assertThat(logs.excludes("plugins/logs/x")).isFalse();
    }

    @Test
    void aSingleStarStopsAtASeparatorAndADoubleStarCrossesIt() {
        Excludes caches = Excludes.of(List.of("plugins/*/cache"));
        Excludes locks = Excludes.of(List.of("**/*.lock"));

        assertThat(caches.excludes("plugins/dynmap/cache")).isTrue();
        assertThat(caches.excludes("plugins/a/b/cache")).isFalse();
        assertThat(locks.excludes("world/session.lock")).isTrue();
        assertThat(locks.excludes("world/region/deep/x.lock")).isTrue();
    }

    @Test
    void aDoubleStarFolderAlsoMatchesTheTopLevel() {
        assertThat(Excludes.of(List.of("**/*.lock")).excludes("server.lock")).isTrue();
    }

    @Test
    void matchingIgnoresCaseAndWindowsSeparators() {
        Excludes logs = Excludes.of(List.of("Logs"));

        assertThat(logs.excludes("logs\\latest.log")).isTrue();
    }

    @Test
    void aSetAddsToTheGlobalListAndBlankEntriesMatchNothing() {
        Excludes both = Excludes.of(List.of("logs", " ")).and(Excludes.of(List.of("cache")));

        assertThat(both.globs()).containsExactly("logs", "cache");
        assertThat(both.excludes("cache/x")).isTrue();
        assertThat(both.excludes("world/level.dat")).isFalse();
    }
}
