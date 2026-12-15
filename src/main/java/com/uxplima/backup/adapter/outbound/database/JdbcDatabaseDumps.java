package com.uxplima.backup.adapter.outbound.database;

import java.io.BufferedWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import com.uxplima.backup.application.port.DatabaseDumps;
import com.uxplima.backup.domain.Engine;
import com.uxplima.backup.domain.SourceSpec;

public final class JdbcDatabaseDumps implements DatabaseDumps {

    private final ExternalDump external;

    public JdbcDatabaseDumps(ExternalDump external) {
        this.external = Objects.requireNonNull(external, "external");
    }

    @Override
    public Path dump(SourceSpec.Database source, Path workDirectory) throws Exception {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(workDirectory, "workDirectory");
        Files.createDirectories(workDirectory);
        Engine engine = source.engine();

        if (source.hasCommand()) {
            Path target = workDirectory.resolve(source.name() + ".sql");
            external.run(source, target);
            return target;
        }
        return switch (engine) {
            case SQLITE -> vacuumInto(source, workDirectory.resolve(source.name() + ".sqlite"));
            case H2 -> scriptTo(source, workDirectory.resolve(source.name() + ".sql"));
            case MYSQL, MARIADB, POSTGRES -> overJdbc(source, workDirectory.resolve(source.name() + ".sql"), engine);
        };
    }

    private Path vacuumInto(SourceSpec.Database source, Path target) throws Exception {
        Files.deleteIfExists(target);
        try (Connection connection = open(source);
                Statement statement = connection.createStatement()) {
            statement.execute(
                    "VACUUM INTO '" + target.toAbsolutePath().toString().replace("'", "''") + "'");
        }
        return target;
    }

    private Path scriptTo(SourceSpec.Database source, Path target) throws Exception {
        Files.deleteIfExists(target);
        try (Connection connection = open(source);
                Statement statement = connection.createStatement()) {
            statement.execute("SCRIPT TO '" + target.toAbsolutePath().toString().replace("'", "''") + "'");
        }
        return target;
    }

    private Path overJdbc(SourceSpec.Database source, Path target, Engine engine) throws Exception {
        try (Connection connection = open(source);
                BufferedWriter out = Files.newBufferedWriter(target, StandardCharsets.UTF_8)) {
            connection.setAutoCommit(false);
            try (Statement statement = connection.createStatement()) {
                if (engine == Engine.POSTGRES) {
                    statement.execute("SET TRANSACTION ISOLATION LEVEL REPEATABLE READ READ ONLY");
                } else {
                    statement.execute("START TRANSACTION WITH CONSISTENT SNAPSHOT");
                }
            }
            out.write("-- uxmBackup dump of " + source.name() + ", taken inside one transaction.\n");
            for (String table : tablesOf(connection)) {
                writeTable(connection, out, table, engine);
            }
            connection.rollback();
        }
        return target;
    }

    private List<String> tablesOf(Connection connection) throws Exception {
        List<String> tables = new ArrayList<>();
        DatabaseMetaData metaData = connection.getMetaData();
        try (ResultSet found =
                metaData.getTables(connection.getCatalog(), connection.getSchema(), "%", new String[] {"TABLE"})) {
            while (found.next()) {
                tables.add(found.getString("TABLE_NAME"));
            }
        }
        return tables;
    }

    private void writeTable(Connection connection, BufferedWriter out, String table, Engine engine) throws Exception {
        String quoted = quoteName(table, engine);
        out.write("\n-- " + table + "\n");
        if (engine != Engine.POSTGRES) {
            try (Statement statement = connection.createStatement();
                    ResultSet create = statement.executeQuery("SHOW CREATE TABLE " + quoted)) {
                if (create.next()) {
                    out.write("DROP TABLE IF EXISTS " + quoted + ";\n");
                    out.write(create.getString(2) + ";\n");
                }
            }
        }
        try (Statement statement = connection.createStatement();
                ResultSet rows = statement.executeQuery("SELECT * FROM " + quoted)) {
            ResultSetMetaData columns = rows.getMetaData();
            while (rows.next()) {
                StringBuilder line =
                        new StringBuilder("INSERT INTO ").append(quoted).append(" VALUES (");
                for (int column = 1; column <= columns.getColumnCount(); column++) {
                    line.append(column == 1 ? "" : ", ").append(literal(rows, column, columns.getColumnType(column)));
                }
                out.write(line.append(");\n").toString());
            }
        }
    }

    private static String literal(ResultSet rows, int column, int type) throws Exception {
        Object value = rows.getObject(column);
        if (value == null) {
            return "NULL";
        }
        return switch (type) {
            case Types.BIGINT,
                    Types.INTEGER,
                    Types.SMALLINT,
                    Types.TINYINT,
                    Types.DECIMAL,
                    Types.NUMERIC,
                    Types.DOUBLE,
                    Types.FLOAT,
                    Types.REAL -> String.valueOf(value);
            case Types.BOOLEAN, Types.BIT -> Boolean.parseBoolean(String.valueOf(value)) ? "1" : "0";
            default -> "'" + String.valueOf(value).replace("\\", "\\\\").replace("'", "''") + "'";
        };
    }

    private static String quoteName(String name, Engine engine) {
        return engine == Engine.POSTGRES ? "\"" + name + "\"" : "`" + name + "`";
    }

    private static Connection open(SourceSpec.Database source) throws Exception {
        if (source.username().isBlank()) {
            return DriverManager.getConnection(source.jdbcUrl());
        }
        return DriverManager.getConnection(source.jdbcUrl(), source.username(), source.password());
    }
}
