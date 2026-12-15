package com.uxplima.backup.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public record Retention(int maxCount, long maxTotalBytes, int maxAgeDays) {

    public static final Retention KEEP_EVERYTHING = new Retention(0, 0L, 0);

    public Retention {
        if (maxCount < 0) {
            throw new IllegalArgumentException("keep-count cannot be negative: " + maxCount);
        }
        if (maxTotalBytes < 0) {
            throw new IllegalArgumentException("keep-size cannot be negative: " + maxTotalBytes);
        }
        if (maxAgeDays < 0) {
            throw new IllegalArgumentException("keep-days cannot be negative: " + maxAgeDays);
        }
    }

    public List<ArchiveInfo> toRemove(List<ArchiveInfo> present, Instant now) {
        Objects.requireNonNull(present, "present");
        Objects.requireNonNull(now, "now");
        List<ArchiveInfo> newestFirst = new ArrayList<>(present);
        newestFirst.sort(null);

        List<ArchiveInfo> remove = new ArrayList<>();
        long total = 0L;
        for (int index = 0; index < newestFirst.size(); index++) {
            ArchiveInfo archive = newestFirst.get(index);
            total += archive.bytes();
            if (index == 0) {
                continue;
            }
            if (isOverCount(index) || isOverSize(total) || isTooOld(archive, now)) {
                remove.add(archive);
            }
        }
        return List.copyOf(remove);
    }

    private boolean isOverCount(int index) {
        return maxCount > 0 && index >= maxCount;
    }

    private boolean isOverSize(long runningTotal) {
        return maxTotalBytes > 0 && runningTotal > maxTotalBytes;
    }

    private boolean isTooOld(ArchiveInfo archive, Instant now) {
        return maxAgeDays > 0 && archive.createdAt().isBefore(now.minus(Duration.ofDays(maxAgeDays)));
    }
}
