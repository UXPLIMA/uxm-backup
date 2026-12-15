package com.uxplima.backup.domain;

import java.util.Objects;

public record ManifestEntry(String path, long bytes, String sha256) {

    public ManifestEntry {
        Objects.requireNonNull(path, "path");
        Objects.requireNonNull(sha256, "sha256");
        if (path.isBlank()) {
            throw new IllegalArgumentException("a manifest entry needs a path");
        }
        if (bytes < 0) {
            throw new IllegalArgumentException("a manifest entry cannot hold fewer than zero bytes: " + bytes);
        }
        if (sha256.length() != 64) {
            throw new IllegalArgumentException("a sha-256 is 64 hex characters, got: " + sha256);
        }
    }
}
