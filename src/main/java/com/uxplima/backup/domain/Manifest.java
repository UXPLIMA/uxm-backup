package com.uxplima.backup.domain;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public record Manifest(
        BackupId id,
        SetName set,
        Instant createdAt,
        String serverVersion,
        String platform,
        Map<String, String> plugins,
        List<String> sources,
        List<ManifestEntry> entries) {

    public Manifest {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(set, "set");
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(serverVersion, "serverVersion");
        Objects.requireNonNull(platform, "platform");
        plugins = Map.copyOf(Objects.requireNonNull(plugins, "plugins"));
        sources = List.copyOf(Objects.requireNonNull(sources, "sources"));
        entries = List.copyOf(Objects.requireNonNull(entries, "entries"));
    }

    public long totalBytes() {
        long total = 0L;
        for (ManifestEntry entry : entries) {
            total += entry.bytes();
        }
        return total;
    }

    public static String fileName() {
        return "manifest.conf";
    }
}
