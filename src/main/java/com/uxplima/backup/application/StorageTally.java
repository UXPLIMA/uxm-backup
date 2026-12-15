package com.uxplima.backup.application;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

import com.uxplima.backup.application.port.ArchiveInfoSource;
import com.uxplima.backup.domain.ArchiveInfo;

public final class StorageTally {

    private final ArchiveInfoSource storages;
    private final AtomicLong bytes = new AtomicLong();
    private final AtomicLong count = new AtomicLong();

    public StorageTally(ArchiveInfoSource storages) {
        this.storages = Objects.requireNonNull(storages, "storages");
    }

    public void refresh() {
        long totalBytes = 0L;
        long totalCount = 0L;
        for (List<ArchiveInfo> held : storages.everything()) {
            for (ArchiveInfo archive : held) {
                totalBytes += archive.bytes();
                totalCount++;
            }
        }
        bytes.set(totalBytes);
        count.set(totalCount);
    }

    public long totalBytes() {
        return bytes.get();
    }

    public long totalCount() {
        return count.get();
    }
}
