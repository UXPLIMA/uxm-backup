package com.uxplima.backup.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

public record RunRecord(
        BackupId id,
        SetName set,
        Instant startedAt,
        @Nullable Instant endedAt,
        RunState state,
        long bytes,
        List<StorageId> storages,
        @Nullable String detail) {

    public RunRecord {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(set, "set");
        Objects.requireNonNull(startedAt, "startedAt");
        Objects.requireNonNull(state, "state");
        storages = List.copyOf(Objects.requireNonNull(storages, "storages"));
        if (bytes < 0) {
            throw new IllegalArgumentException("a run cannot write fewer than zero bytes: " + bytes);
        }
    }

    public static RunRecord started(BackupId id, SetName set, Instant at) {
        return new RunRecord(id, set, at, null, RunState.RUNNING, 0L, List.of(), null);
    }

    public @Nullable Duration took() {
        return endedAt == null ? null : Duration.between(startedAt, endedAt);
    }
}
