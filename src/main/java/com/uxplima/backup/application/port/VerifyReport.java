package com.uxplima.backup.application.port;

import java.util.List;
import java.util.Objects;

import com.uxplima.backup.domain.BackupId;

public record VerifyReport(BackupId id, int checked, List<String> missing, List<String> damaged) {

    public VerifyReport {
        Objects.requireNonNull(id, "id");
        missing = List.copyOf(Objects.requireNonNull(missing, "missing"));
        damaged = List.copyOf(Objects.requireNonNull(damaged, "damaged"));
        if (checked < 0) {
            throw new IllegalArgumentException("a report cannot check fewer than zero entries: " + checked);
        }
    }

    public boolean isWhole() {
        return missing.isEmpty() && damaged.isEmpty();
    }
}
