package com.uxplima.backup.application;

import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.uxplima.backup.application.port.Archives;
import com.uxplima.backup.application.port.BackupStorage;
import com.uxplima.backup.application.port.LocalFiles;
import com.uxplima.backup.application.port.Storages;
import com.uxplima.backup.application.port.VerifyReport;
import com.uxplima.backup.domain.BackupId;
import com.uxplima.backup.domain.Manifest;

public final class VerifyArchive {

    private final Archives archives;
    private final Storages storages;
    private final LocalFiles files;
    private final Path workDirectory;

    public VerifyArchive(Archives archives, Storages storages, LocalFiles files, Path workDirectory) {
        this.archives = Objects.requireNonNull(archives, "archives");
        this.storages = Objects.requireNonNull(storages, "storages");
        this.files = Objects.requireNonNull(files, "files");
        this.workDirectory = Objects.requireNonNull(workDirectory, "workDirectory");
    }

    public Optional<VerifyReport> of(BackupId id) {
        Objects.requireNonNull(id, "id");
        for (BackupStorage storage : storages.all()) {
            Optional<VerifyReport> report = from(storage, id);
            if (report.isPresent()) {
                return report;
            }
        }
        return Optional.empty();
    }

    public Optional<VerifyReport> from(BackupStorage storage, BackupId id) {
        Objects.requireNonNull(storage, "storage");
        Objects.requireNonNull(id, "id");
        Path local = workDirectory.resolve("verify").resolve(id.fileName());
        try {
            Optional<Path> fetched = storage.fetch(id, local);
            if (fetched.isEmpty()) {
                return Optional.empty();
            }
            try {
                return Optional.of(archives.verify(fetched.get()));
            } finally {
                removeQuietly(fetched.get());
            }
        } catch (Exception cannotVerify) {
            return Optional.of(new VerifyReport(id, 0, List.of(), List.of(String.valueOf(cannotVerify.getMessage()))));
        }
    }

    public Optional<Manifest> manifestOf(BackupId id) {
        Objects.requireNonNull(id, "id");
        for (BackupStorage storage : storages.all()) {
            Path local = workDirectory.resolve("verify").resolve(id.fileName());
            try {
                Optional<Path> fetched = storage.fetch(id, local);
                if (fetched.isEmpty()) {
                    continue;
                }
                try {
                    return Optional.of(archives.manifestOf(fetched.get()));
                } finally {
                    removeQuietly(fetched.get());
                }
            } catch (Exception cannotRead) {
                return Optional.empty();
            }
        }
        return Optional.empty();
    }

    private void removeQuietly(Path path) {
        try {
            files.removeWorkTree(path);
        } catch (Exception cannotRemove) {
            // ignored
        }
    }
}
