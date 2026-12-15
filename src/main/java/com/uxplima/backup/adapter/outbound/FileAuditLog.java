package com.uxplima.backup.adapter.outbound;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Objects;

import org.slf4j.Logger;

public final class FileAuditLog implements com.uxplima.backup.application.port.AuditLog {

    private final Path file;
    private final Logger logger;

    public FileAuditLog(Path file, Logger logger) {
        this.file = Objects.requireNonNull(file, "file");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    @Override
    public synchronized void wrote(String line) {
        Objects.requireNonNull(line, "line");
        logger.info("[audit] {}", line);
        try {
            Path parent = file.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.writeString(
                    file,
                    line + System.lineSeparator(),
                    StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND);
        } catch (IOException cannotWrite) {
            logger.error("Cannot write the audit file {}", file, cannotWrite);
        }
    }
}
