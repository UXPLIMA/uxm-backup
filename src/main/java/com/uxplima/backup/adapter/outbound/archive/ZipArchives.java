package com.uxplima.backup.adapter.outbound.archive;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import com.uxplima.backup.application.port.ArchiveWriter;
import com.uxplima.backup.application.port.Archives;
import com.uxplima.backup.application.port.VerifyReport;
import com.uxplima.backup.domain.Manifest;
import com.uxplima.backup.domain.ManifestEntry;

public final class ZipArchives implements Archives {

    private static final int BUFFER = 64 * 1024;

    private final int compressionLevel;

    public ZipArchives(int compressionLevel) {
        if (compressionLevel < 0 || compressionLevel > 9) {
            throw new IllegalArgumentException("the compression level is 0 to 9, got: " + compressionLevel);
        }
        this.compressionLevel = compressionLevel;
    }

    @Override
    public ArchiveWriter create(Path target) throws IOException {
        return new ZipArchiveWriter(target, compressionLevel);
    }

    @Override
    public Manifest manifestOf(Path archive) throws IOException {
        Objects.requireNonNull(archive, "archive");
        try (ZipInputStream zip = open(archive)) {
            ZipEntry entry = zip.getNextEntry();
            while (entry != null) {
                if (Manifest.fileName().equals(entry.getName())) {
                    return ManifestCodec.read(new String(zip.readAllBytes(), StandardCharsets.UTF_8));
                }
                entry = zip.getNextEntry();
            }
        }
        throw new IOException("this archive has no " + Manifest.fileName() + ": " + archive);
    }

    @Override
    public VerifyReport verify(Path archive) throws IOException {
        Objects.requireNonNull(archive, "archive");
        Manifest manifest = manifestOf(archive);
        Map<String, ManifestEntry> expected = new HashMap<>();
        for (ManifestEntry entry : manifest.entries()) {
            expected.put(entry.path(), entry);
        }

        List<String> damaged = new ArrayList<>();
        int checked = 0;
        try (ZipInputStream zip = open(archive)) {
            ZipEntry entry = zip.getNextEntry();
            while (entry != null) {
                ManifestEntry wanted = expected.remove(entry.getName());
                if (wanted != null) {
                    checked++;
                    if (!wanted.sha256().equals(sha256Of(zip))) {
                        damaged.add(wanted.path());
                    }
                }
                entry = zip.getNextEntry();
            }
        }
        List<String> missing = new ArrayList<>(expected.keySet());
        missing.sort(null);
        damaged.sort(null);
        return new VerifyReport(manifest.id(), checked, missing, damaged);
    }

    @Override
    public void extract(Path archive, Path target) throws IOException {
        Objects.requireNonNull(archive, "archive");
        Objects.requireNonNull(target, "target");
        Path root = target.toAbsolutePath().normalize();
        Files.createDirectories(root);

        try (ZipInputStream zip = open(archive)) {
            ZipEntry entry = zip.getNextEntry();
            while (entry != null) {
                Path where = root.resolve(entry.getName()).normalize();
                if (!where.startsWith(root)) {
                    throw new IOException("this archive names a path outside the target: " + entry.getName());
                }
                if (entry.isDirectory()) {
                    Files.createDirectories(where);
                } else {
                    Path parent = where.getParent();
                    if (parent != null) {
                        Files.createDirectories(parent);
                    }
                    Files.copy(zip, where);
                }
                entry = zip.getNextEntry();
            }
        }
    }

    private static ZipInputStream open(Path archive) throws IOException {
        return new ZipInputStream(new BufferedInputStream(Files.newInputStream(archive), BUFFER));
    }

    private static String sha256Of(InputStream content) throws IOException {
        MessageDigest sha = ZipArchiveWriter.sha256();
        byte[] buffer = new byte[BUFFER];
        int read = content.read(buffer);
        while (read > 0) {
            sha.update(buffer, 0, read);
            read = content.read(buffer);
        }
        return HexFormat.of().formatHex(sha.digest());
    }
}
