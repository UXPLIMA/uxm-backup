package com.uxplima.backup.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

public record RestoreItem(Kind kind, String archivePrefix, String target, long bytes) {

    public enum Kind {
        WORLD,

        FILES,

        DATABASE
    }

    public RestoreItem {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(archivePrefix, "archivePrefix");
        Objects.requireNonNull(target, "target");
        if (bytes < 0) {
            throw new IllegalArgumentException("a restore item cannot hold fewer than zero bytes: " + bytes);
        }
    }

    public static List<RestoreItem> of(Manifest manifest, String databaseFolder) {
        Objects.requireNonNull(manifest, "manifest");
        Objects.requireNonNull(databaseFolder, "databaseFolder");

        List<RestoreItem> items = new ArrayList<>();
        for (String source : manifest.sources()) {
            RestoreItem item = itemOf(manifest, source, databaseFolder);
            if (item != null) {
                items.add(item);
            }
        }
        items.sort((left, right) -> Long.compare(right.bytes, left.bytes));
        return List.copyOf(items);
    }

    private static @Nullable RestoreItem itemOf(Manifest manifest, String source, String databaseFolder) {
        if (source.startsWith("world/")) {
            String name = source.substring("world/".length());
            return sized(Kind.WORLD, manifest, "worlds/" + name, name);
        }
        if (source.startsWith("path/")) {
            String path = source.substring("path/".length());
            return sized(Kind.FILES, manifest, "files/" + path, path);
        }
        if (source.startsWith("database/")) {
            String name = source.substring("database/".length());
            String prefix = dumpOf(manifest, name);
            if (prefix == null) {
                return null;
            }
            String file = prefix.substring("databases/".length());
            return sized(Kind.DATABASE, manifest, prefix, databaseFolder + "/" + file);
        }
        return null;
    }

    private static @Nullable String dumpOf(Manifest manifest, String name) {
        String start = "databases/" + name + ".";
        for (ManifestEntry entry : manifest.entries()) {
            if (entry.path().startsWith(start)) {
                return entry.path();
            }
        }
        return null;
    }

    private static @Nullable RestoreItem sized(Kind kind, Manifest manifest, String prefix, String target) {
        long bytes = 0L;
        boolean found = false;
        for (ManifestEntry entry : manifest.entries()) {
            String path = entry.path();
            if (path.equals(prefix) || path.startsWith(prefix + "/")) {
                bytes += entry.bytes();
                found = true;
            }
        }
        return found ? new RestoreItem(kind, prefix, target, bytes) : null;
    }
}
