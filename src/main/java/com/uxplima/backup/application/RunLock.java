package com.uxplima.backup.application;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import com.uxplima.backup.domain.BackupId;

public final class RunLock {

    private final AtomicReference<BackupId> holder = new AtomicReference<>();

    public Optional<BackupId> take(BackupId id) {
        return Optional.ofNullable(holder.compareAndExchange(null, id));
    }

    public void release(BackupId id) {
        holder.compareAndSet(id, null);
    }

    public Optional<BackupId> held() {
        return Optional.ofNullable(holder.get());
    }
}
