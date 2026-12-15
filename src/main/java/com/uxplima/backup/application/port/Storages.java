package com.uxplima.backup.application.port;

import java.util.List;
import java.util.Optional;

import com.uxplima.backup.domain.StorageId;

public interface Storages {

    List<BackupStorage> all();

    Optional<BackupStorage> byId(StorageId id);
}
