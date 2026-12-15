package com.uxplima.backup.domain;

import java.util.Locale;

public enum Engine {
    SQLITE,

    H2,

    MYSQL,

    MARIADB,

    POSTGRES;

    public static Engine ofUrl(String jdbcUrl) {
        String url = jdbcUrl.toLowerCase(Locale.ROOT);
        if (url.startsWith("jdbc:sqlite:")) {
            return SQLITE;
        }
        if (url.startsWith("jdbc:h2:")) {
            return H2;
        }
        if (url.startsWith("jdbc:mariadb:")) {
            return MARIADB;
        }
        if (url.startsWith("jdbc:mysql:")) {
            return MYSQL;
        }
        if (url.startsWith("jdbc:postgresql:")) {
            return POSTGRES;
        }
        throw new IllegalArgumentException("this plugin cannot dump the database this url names: " + jdbcUrl);
    }

    public boolean isFile() {
        return this == SQLITE || this == H2;
    }
}
