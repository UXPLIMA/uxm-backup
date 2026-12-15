package com.uxplima.backup.domain;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public record ManifestHeader(
        BackupId id,
        SetName set,
        Instant createdAt,
        String serverVersion,
        String platform,
        Map<String, String> plugins,
        List<String> sources) {

    public ManifestHeader {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(set, "set");
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(serverVersion, "serverVersion");
        Objects.requireNonNull(platform, "platform");
        plugins = Map.copyOf(Objects.requireNonNull(plugins, "plugins"));
        sources = List.copyOf(Objects.requireNonNull(sources, "sources"));
    }

    public Manifest with(List<ManifestEntry> entries) {
        return new Manifest(id, set, createdAt, serverVersion, platform, plugins, sources, entries);
    }
}
