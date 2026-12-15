package com.uxplima.backup.application.port;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;

import com.uxplima.backup.domain.Excludes;
import com.uxplima.backup.domain.Manifest;
import com.uxplima.backup.domain.ManifestHeader;

public interface ArchiveWriter extends AutoCloseable {

    void add(String archivePath, Path file) throws IOException;

    void addTree(String archivePrefix, Path root, Excludes excludes) throws IOException;

    void add(String archivePath, InputStream content) throws IOException;

    Manifest finish(ManifestHeader header) throws IOException;

    long bytesWritten();

    @Override
    void close() throws IOException;
}
