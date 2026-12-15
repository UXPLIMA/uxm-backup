package com.uxplima.backup.domain;

import java.util.Objects;

import org.jspecify.annotations.Nullable;

public sealed interface SourceSpec {

    String label();

    record World(String name) implements SourceSpec {

        public World {
            Objects.requireNonNull(name, "name");
            if (name.isBlank()) {
                throw new IllegalArgumentException("a world name must not be blank");
            }
        }

        @Override
        public String label() {
            return "world/" + name;
        }
    }

    record Files(String path) implements SourceSpec {

        public Files {
            Objects.requireNonNull(path, "path");
            if (path.isBlank()) {
                throw new IllegalArgumentException("a path must not be blank");
            }
        }

        @Override
        public String label() {
            return "path/" + path;
        }
    }

    record Database(
            String name,
            String jdbcUrl,
            String username,
            String password,
            @Nullable String command) implements SourceSpec {

        public Database {
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(jdbcUrl, "jdbcUrl");
            Objects.requireNonNull(username, "username");
            Objects.requireNonNull(password, "password");
            if (name.isBlank()) {
                throw new IllegalArgumentException("a database source needs a name");
            }
        }

        public static Database over(String name, String jdbcUrl, String username, String password) {
            return new Database(name, jdbcUrl, username, password, null);
        }

        public boolean hasCommand() {
            return command != null && !command.isBlank();
        }

        public Engine engine() {
            return Engine.ofUrl(jdbcUrl);
        }

        @Override
        public String label() {
            return "database/" + name;
        }
    }
}
