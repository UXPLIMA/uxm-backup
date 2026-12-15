package com.uxplima.backup.domain;

import java.util.List;
import java.util.Objects;

public record BackupSet(
        SetName name, List<SourceSpec> sources, Excludes excludes, List<StorageId> storages, Schedule schedule) {

    public BackupSet {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(excludes, "excludes");
        Objects.requireNonNull(schedule, "schedule");
        sources = List.copyOf(Objects.requireNonNull(sources, "sources"));
        storages = List.copyOf(Objects.requireNonNull(storages, "storages"));
        if (sources.isEmpty()) {
            throw new IllegalArgumentException(
                    "the set " + name + " takes nothing; give it a world, a path or a database");
        }
        if (storages.isEmpty()) {
            throw new IllegalArgumentException("the set " + name + " has nowhere to go; name a storage");
        }
    }

    public boolean isScheduled() {
        return !(schedule instanceof Schedule.Never);
    }

    public List<String> worlds() {
        return sources.stream()
                .filter(source -> source instanceof SourceSpec.World)
                .map(source -> ((SourceSpec.World) source).name())
                .toList();
    }
}
