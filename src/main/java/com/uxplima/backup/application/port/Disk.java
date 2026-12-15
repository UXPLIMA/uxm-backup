package com.uxplima.backup.application.port;

import java.nio.file.Path;

import com.uxplima.backup.domain.Excludes;

public interface Disk {

    long usableBytes(Path path);

    long sizeOf(Path root, Excludes excludes);
}
