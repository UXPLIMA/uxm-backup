package com.uxplima.backup.application.port;

import com.uxplima.backup.domain.BackupId;

public interface Progress {

    void started(BackupId id, long estimatedBytes);

    void advanced(BackupId id, long doneBytes);

    void finished(BackupId id, boolean success, String detail);
}
