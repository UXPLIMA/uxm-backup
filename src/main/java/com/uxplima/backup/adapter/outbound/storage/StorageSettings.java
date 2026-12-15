package com.uxplima.backup.adapter.outbound.storage;

import java.util.Map;
import java.util.Objects;

import com.uxplima.backup.domain.Retention;
import com.uxplima.backup.domain.StorageId;

public record StorageSettings(
        StorageId id, String type, boolean enabled, Retention retention, Map<String, String> options) {

    public StorageSettings {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(retention, "retention");
        options = Map.copyOf(Objects.requireNonNull(options, "options"));
    }

    public String get(String key, String fallback) {
        return options.getOrDefault(key, fallback);
    }

    public String need(String key) {
        String value = options.get(key);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("the storage " + id + " is a " + type + " and needs " + key);
        }
        return value;
    }

    public int getInt(String key, int fallback) {
        try {
            return Integer.parseInt(get(key, String.valueOf(fallback)).trim());
        } catch (NumberFormatException notANumber) {
            return fallback;
        }
    }

    public boolean getBoolean(String key, boolean fallback) {
        return Boolean.parseBoolean(get(key, String.valueOf(fallback)).trim());
    }
}
