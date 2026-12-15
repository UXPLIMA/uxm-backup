package com.uxplima.backup.bootstrap;

import java.util.List;
import java.util.Objects;

import com.uxplima.uxmlib.storage.migration.Migration;
import com.uxplima.uxmlib.storage.migration.MigrationResources;

final class SchemaMigrations {

    private SchemaMigrations() {}

    static List<Migration> load(ClassLoader classLoader, String directory) {
        Objects.requireNonNull(classLoader, "classLoader");
        Objects.requireNonNull(directory, "directory");
        List<Migration> migrations = MigrationResources.load(classLoader, directory);
        if (migrations.isEmpty()) {
            throw new IllegalStateException("No schema migration was found under " + directory);
        }
        return migrations;
    }
}
