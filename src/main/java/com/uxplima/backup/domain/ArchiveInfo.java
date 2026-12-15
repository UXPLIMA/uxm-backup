package com.uxplima.backup.domain;

import java.time.Instant;
import java.util.Objects;

public record ArchiveInfo(BackupId id, long bytes, Instant createdAt) implements Comparable<ArchiveInfo> {

    public ArchiveInfo {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(createdAt, "createdAt");
        if (bytes < 0) {
            throw new IllegalArgumentException("an archive cannot hold fewer than zero bytes: " + bytes);
        }
    }

    @Override
    public int compareTo(ArchiveInfo other) {
        int byTime = other.createdAt.compareTo(createdAt);
        return byTime != 0 ? byTime : id.compareTo(other.id);
    }
}
