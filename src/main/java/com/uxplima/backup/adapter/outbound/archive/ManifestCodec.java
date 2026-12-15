package com.uxplima.backup.adapter.outbound.archive;

import java.io.BufferedReader;
import java.io.StringReader;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.uxplima.backup.domain.BackupId;
import com.uxplima.backup.domain.Manifest;
import com.uxplima.backup.domain.ManifestEntry;
import com.uxplima.backup.domain.SetName;
import org.spongepowered.configurate.ConfigurateException;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

final class ManifestCodec {

    private ManifestCodec() {}

    static String write(Manifest manifest) {
        Objects.requireNonNull(manifest, "manifest");
        StringBuilder out = new StringBuilder();
        out.append("# Written by uxmBackup. Do not edit: verify reads this file.\n");
        out.append("id = ").append(quote(manifest.id().value())).append('\n');
        out.append("set = ").append(quote(manifest.set().value())).append('\n');
        out.append("created-at = ")
                .append(quote(manifest.createdAt().toString()))
                .append('\n');
        out.append("server-version = ").append(quote(manifest.serverVersion())).append('\n');
        out.append("platform = ").append(quote(manifest.platform())).append('\n');

        out.append("sources = [\n");
        for (String source : manifest.sources()) {
            out.append("  ").append(quote(source)).append('\n');
        }
        out.append("]\n");

        out.append("plugins {\n");
        manifest.plugins()
                .forEach((name, version) -> out.append("  ")
                        .append(quote(name))
                        .append(" = ")
                        .append(quote(version))
                        .append('\n'));
        out.append("}\n");

        out.append("entries = [\n");
        for (ManifestEntry entry : manifest.entries()) {
            out.append("  { path = ")
                    .append(quote(entry.path()))
                    .append(", bytes = ")
                    .append(entry.bytes())
                    .append(", sha256 = ")
                    .append(quote(entry.sha256()))
                    .append(" }\n");
        }
        out.append("]\n");
        return out.toString();
    }

    static Manifest read(String text) throws ConfigurateException {
        Objects.requireNonNull(text, "text");
        ConfigurationNode root = HoconConfigurationLoader.builder()
                .source(() -> new BufferedReader(new StringReader(text)))
                .build()
                .load();

        Map<String, String> plugins = new LinkedHashMap<>();
        root.node("plugins").childrenMap().forEach((name, version) -> {
            String value = version.getString();
            if (value != null) {
                plugins.put(String.valueOf(name), value);
            }
        });

        List<String> sources = new ArrayList<>();
        for (ConfigurationNode source : root.node("sources").childrenList()) {
            String value = source.getString();
            if (value != null) {
                sources.add(value);
            }
        }

        List<ManifestEntry> entries = new ArrayList<>();
        for (ConfigurationNode entry : root.node("entries").childrenList()) {
            entries.add(
                    new ManifestEntry(text(entry, "path"), entry.node("bytes").getLong(), text(entry, "sha256")));
        }

        return new Manifest(
                new BackupId(text(root, "id")),
                new SetName(text(root, "set")),
                Instant.parse(text(root, "created-at")),
                text(root, "server-version"),
                text(root, "platform"),
                plugins,
                sources,
                entries);
    }

    private static String text(ConfigurationNode node, String path) {
        String value = node.node(path).getString();
        if (value == null) {
            throw new IllegalArgumentException("this manifest has no " + path);
        }
        return value;
    }

    private static String quote(String value) {
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
