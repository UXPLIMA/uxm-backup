package com.uxplima.backup.adapter.outbound.storage;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

import com.uxplima.backup.application.port.BackupStorage;
import com.uxplima.backup.application.port.Storages;
import com.uxplima.backup.domain.StorageId;
import org.slf4j.Logger;

public final class ConfiguredStorages implements Storages {

    private final Supplier<List<StorageSettings>> source;
    private final Path dataFolder;
    private final Logger logger;
    private volatile List<BackupStorage> built = List.of();

    public ConfiguredStorages(Supplier<List<StorageSettings>> source, Path dataFolder, Logger logger) {
        this.source = Objects.requireNonNull(source, "source");
        this.dataFolder = Objects.requireNonNull(dataFolder, "dataFolder");
        this.logger = Objects.requireNonNull(logger, "logger");
        rebuild();
    }

    public void rebuild() {
        List<BackupStorage> made = new ArrayList<>();
        for (StorageSettings settings : source.get()) {
            if (!settings.enabled()) {
                continue;
            }
            try {
                made.add(build(settings));
            } catch (RuntimeException cannotBuild) {
                logger.warn(
                        "The storage {} is off, because it cannot be built: {}",
                        settings.id(),
                        cannotBuild.getMessage());
            }
        }
        this.built = List.copyOf(made);
    }

    @Override
    public List<BackupStorage> all() {
        return built;
    }

    @Override
    public Optional<BackupStorage> byId(StorageId id) {
        Objects.requireNonNull(id, "id");
        for (BackupStorage storage : built) {
            if (storage.id().equals(id)) {
                return Optional.of(storage);
            }
        }
        return Optional.empty();
    }

    public List<Path> localFolders() {
        List<Path> folders = new ArrayList<>();
        for (BackupStorage storage : built) {
            if (storage instanceof LocalStorage local) {
                folders.add(local.folder());
            }
        }
        return List.copyOf(folders);
    }

    private Path folderOf(StorageSettings settings) {
        Path written = Path.of(settings.get("folder", "archives"));
        return written.isAbsolute() ? written : dataFolder.resolve(written);
    }

    private BackupStorage build(StorageSettings settings) {
        String type = settings.type().toLowerCase(Locale.ROOT);
        return switch (type) {
            case "local" -> new LocalStorage(settings.id(), folderOf(settings), settings.retention());
            case "sftp" -> new SftpStorage(settings.id(), settings.retention(), settings);
            case "ftps" -> new FtpsStorage(settings.id(), settings.retention(), settings);
            case "webdav" -> new WebDavStorage(settings.id(), settings.retention(), settings);
            case "s3" -> new S3Storage(settings.id(), settings.retention(), settings);
            default -> throw new IllegalStateException("this plugin has no storage of type " + settings.type());
        };
    }
}
