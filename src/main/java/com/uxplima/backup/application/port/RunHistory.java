package com.uxplima.backup.application.port;

import java.util.List;
import java.util.Optional;

import com.uxplima.backup.domain.BackupId;
import com.uxplima.backup.domain.RunRecord;

public interface RunHistory {

    void save(RunRecord run);

    List<RunRecord> recent(int limit);

    Optional<RunRecord> find(BackupId id);

    void closeInterrupted();
}
