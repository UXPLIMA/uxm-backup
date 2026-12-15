package com.uxplima.backup.application;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import com.uxplima.backup.application.port.BackupStorage;
import com.uxplima.backup.application.port.Storages;
import com.uxplima.backup.domain.ArchiveInfo;
import com.uxplima.backup.domain.StorageId;

public final class PruneStorages {

    public record Pruned(StorageId storage, List<ArchiveInfo> removed, int kept, String failure) {

        public Pruned {
            Objects.requireNonNull(storage, "storage");
            Objects.requireNonNull(failure, "failure");
            removed = List.copyOf(Objects.requireNonNull(removed, "removed"));
        }

        public boolean isDone() {
            return failure.isEmpty();
        }

        public long bytesFreed() {
            long total = 0L;
            for (ArchiveInfo archive : removed) {
                total += archive.bytes();
            }
            return total;
        }
    }

    private final Storages storages;
    private final Clock clock;

    public PruneStorages(Storages storages, Clock clock) {
        this.storages = Objects.requireNonNull(storages, "storages");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public List<Pruned> all() {
        List<Pruned> results = new ArrayList<>();
        for (BackupStorage storage : storages.all()) {
            results.add(one(storage));
        }
        return List.copyOf(results);
    }

    public Pruned one(BackupStorage storage) {
        Objects.requireNonNull(storage, "storage");
        try {
            List<ArchiveInfo> present = storage.list();
            List<ArchiveInfo> going = storage.retention().toRemove(present, clock.instant());
            List<ArchiveInfo> gone = new ArrayList<>();
            for (ArchiveInfo archive : going) {
                storage.delete(archive.id());
                gone.add(archive);
            }
            return new Pruned(storage.id(), gone, present.size() - gone.size(), "");
        } catch (Exception cannotPrune) {
            return new Pruned(storage.id(), List.of(), 0, String.valueOf(cannotPrune.getMessage()));
        }
    }
}
