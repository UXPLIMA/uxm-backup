package com.uxplima.backup.adapter.outbound.archive;

import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import com.uxplima.backup.application.port.ArchiveWriter;
import com.uxplima.backup.domain.Excludes;
import com.uxplima.backup.domain.Manifest;
import com.uxplima.backup.domain.ManifestEntry;
import com.uxplima.backup.domain.ManifestHeader;

public final class ZipArchiveWriter implements ArchiveWriter {

    private static final int BUFFER = 64 * 1024;

    private final ZipOutputStream zip;
    private final List<ManifestEntry> entries = new ArrayList<>();
    private long bytes;

    ZipArchiveWriter(Path target, int compressionLevel) throws IOException {
        Objects.requireNonNull(target, "target");
        Path parent = target.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        this.zip = new ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(target), BUFFER));
        this.zip.setLevel(compressionLevel);
    }

    @Override
    public void add(String archivePath, Path file) throws IOException {
        Objects.requireNonNull(archivePath, "archivePath");
        Objects.requireNonNull(file, "file");
        try (InputStream in = Files.newInputStream(file)) {
            write(archivePath, in);
        }
    }

    @Override
    public void addTree(String archivePrefix, Path root, Excludes excludes) throws IOException {
        Objects.requireNonNull(archivePrefix, "archivePrefix");
        Objects.requireNonNull(root, "root");
        Objects.requireNonNull(excludes, "excludes");
        if (!Files.exists(root)) {
            return;
        }
        if (Files.isRegularFile(root)) {
            if (!excludes.excludes(archivePrefix)) {
                add(archivePrefix, root);
            }
            return;
        }
        Files.walkFileTree(root, new SimpleFileVisitor<Path>() {

            @Override
            public FileVisitResult preVisitDirectory(Path directory, BasicFileAttributes attributes) {
                String path = pathOf(archivePrefix, root, directory);
                return excludes.excludes(path) ? FileVisitResult.SKIP_SUBTREE : FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
                if (!attributes.isRegularFile()) {
                    return FileVisitResult.CONTINUE;
                }
                String path = pathOf(archivePrefix, root, file);
                if (!excludes.excludes(path)) {
                    add(path, file);
                }
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFileFailed(Path file, IOException failed) {
                return FileVisitResult.CONTINUE;
            }
        });
    }

    @Override
    public void add(String archivePath, InputStream content) throws IOException {
        Objects.requireNonNull(archivePath, "archivePath");
        Objects.requireNonNull(content, "content");
        write(archivePath, content);
    }

    @Override
    public Manifest finish(ManifestHeader header) throws IOException {
        Objects.requireNonNull(header, "header");
        Manifest manifest = header.with(entries);
        zip.putNextEntry(new ZipEntry(Manifest.fileName()));
        zip.write(ManifestCodec.write(manifest).getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
        zip.finish();
        return manifest;
    }

    @Override
    public long bytesWritten() {
        return bytes;
    }

    @Override
    public void close() throws IOException {
        zip.close();
    }

    private void write(String archivePath, InputStream content) throws IOException {
        MessageDigest sha = sha256();
        zip.putNextEntry(new ZipEntry(archivePath));
        byte[] buffer = new byte[BUFFER];
        long size = 0L;
        int read = content.read(buffer);
        while (read > 0) {
            sha.update(buffer, 0, read);
            zip.write(buffer, 0, read);
            size += read;
            read = content.read(buffer);
        }
        zip.closeEntry();
        bytes += size;
        entries.add(new ManifestEntry(archivePath, size, HexFormat.of().formatHex(sha.digest())));
    }

    private static String pathOf(String prefix, Path root, Path file) {
        String relative = root.relativize(file).toString().replace('\\', '/');
        return relative.isEmpty() ? prefix : prefix + "/" + relative;
    }

    static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("this java has no SHA-256", impossible);
        }
    }
}
