package com.uxplima.backup.application.port;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import com.uxplima.backup.domain.ArchiveInfo;
import com.uxplima.backup.domain.BackupId;
import com.uxplima.backup.domain.Retention;
import com.uxplima.backup.domain.StorageId;

public interface BackupStorage {

    StorageId id();

    Retention retention();

    void put(Path archive, BackupId id) throws Exception;

    List<ArchiveInfo> list() throws Exception;

    Optional<Path> fetch(BackupId id, Path target) throws Exception;

    void delete(BackupId id) throws Exception;

    boolean isReachable();
}
