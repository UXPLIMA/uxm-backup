package com.uxplima.backup.adapter.outbound.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

import com.uxplima.backup.application.port.BackupStorage;
import com.uxplima.backup.domain.ArchiveInfo;
import com.uxplima.backup.domain.BackupId;
import com.uxplima.backup.domain.Retention;
import com.uxplima.backup.domain.StorageId;

public final class LocalStorage implements BackupStorage {

    private final StorageId id;
    private final Path folder;
    private final Retention retention;

    public LocalStorage(StorageId id, Path folder, Retention retention) {
        this.id = Objects.requireNonNull(id, "id");
        this.folder = Objects.requireNonNull(folder, "folder").toAbsolutePath().normalize();
        this.retention = Objects.requireNonNull(retention, "retention");
    }

    public Path folder() {
        return folder;
    }

    @Override
    public StorageId id() {
        return id;
    }

    @Override
    public Retention retention() {
        return retention;
    }

    @Override
    public void put(Path archive, BackupId backup) throws IOException {
        Files.createDirectories(folder);
        Files.copy(archive, folder.resolve(backup.fileName()), StandardCopyOption.REPLACE_EXISTING);
    }

    @Override
    public List<ArchiveInfo> list() throws IOException {
        if (!Files.isDirectory(folder)) {
            return List.of();
        }
        List<ArchiveInfo> found = new ArrayList<>();
        try (Stream<Path> files = Files.list(folder)) {
            for (Path file : files.toList()) {
                Optional<BackupId> backup =
                        BackupId.ofFileName(file.getFileName().toString());
                if (backup.isEmpty() || !Files.isRegularFile(file)) {
                    continue;
                }
                Instant at = backup.get()
                        .at()
                        .orElseGet(() -> Instant.ofEpochMilli(file.toFile().lastModified()));
                found.add(new ArchiveInfo(backup.get(), Files.size(file), at));
            }
        }
        found.sort(null);
        return List.copyOf(found);
    }

    @Override
    public Optional<Path> fetch(BackupId backup, Path target) {
        Path file = folder.resolve(backup.fileName());
        return Files.isRegularFile(file) ? Optional.of(file) : Optional.empty();
    }

    @Override
    public void delete(BackupId backup) throws IOException {
        Files.deleteIfExists(folder.resolve(backup.fileName()));
    }

    @Override
    public boolean isReachable() {
        return Files.isDirectory(folder) || folder.toFile().mkdirs();
    }
}
