package com.uxplima.backup.adapter.outbound;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

import com.uxplima.backup.application.port.RunHistory;
import com.uxplima.backup.domain.BackupId;
import com.uxplima.backup.domain.RunRecord;
import com.uxplima.backup.domain.RunState;
import com.uxplima.backup.domain.SetName;
import com.uxplima.backup.domain.StorageId;
import com.uxplima.uxmlib.storage.sql.Database;
import com.uxplima.uxmlib.storage.sql.StatementBinder;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

public final class SqlRunHistory implements RunHistory {

    private static final Pattern COMMAS = Pattern.compile(",");

    private static final List<String> COLUMNS =
            List.of("id", "set_name", "started_at", "ended_at", "state", "bytes", "storages", "detail");
    private final String table;
    private final String selectRecentSql;
    private final String selectOneSql;
    private final String closeRunningSql;

    private final Database database;
    private final Logger logger;

    public SqlRunHistory(Database database, String table, Logger logger) {
        this.table = Objects.requireNonNull(table, "table");
        this.selectRecentSql = "SELECT id, set_name, started_at, ended_at, state, bytes, storages, detail FROM " + table
                + " ORDER BY started_at DESC LIMIT ?";
        this.selectOneSql = "SELECT id, set_name, started_at, ended_at, state, bytes, storages, detail FROM " + table
                + " WHERE id = ?";
        this.closeRunningSql = "UPDATE " + table + " SET state = ?, detail = ? WHERE state = ?";
        this.database = Objects.requireNonNull(database, "database");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    @Override
    public void save(RunRecord run) {
        Objects.requireNonNull(run, "run");
        String upsert = database.dialect().upsert(table, "id", COLUMNS);
        StatementBinder binder = statement -> {
            statement.setString(1, run.id().value());
            statement.setString(2, run.set().value());
            statement.setLong(3, run.startedAt().toEpochMilli());
            statement.setLong(4, run.endedAt() == null ? 0L : run.endedAt().toEpochMilli());
            statement.setString(5, run.state().name());
            statement.setLong(6, run.bytes());
            statement.setString(7, join(run.storages()));
            statement.setString(8, run.detail() == null ? "" : cut(run.detail()));
        };
        try {
            database.inTransaction(sql -> sql.update(upsert, binder));
        } catch (RuntimeException unwritable) {
            logger.error("Cannot write the history row of the run {}", run.id(), unwritable);
        }
    }

    @Override
    public List<RunRecord> recent(int limit) {
        if (limit < 1) {
            throw new IllegalArgumentException("limit must be at least 1, got: " + limit);
        }
        try {
            return database.transaction(
                    sql -> sql.query(selectRecentSql, statement -> statement.setInt(1, limit), SqlRunHistory::toRun));
        } catch (RuntimeException unreadable) {
            logger.error("Cannot read the backup history", unreadable);
            return List.of();
        }
    }

    @Override
    public Optional<RunRecord> find(BackupId id) {
        Objects.requireNonNull(id, "id");
        try {
            return database.transaction(sql -> sql.queryFirst(
                    selectOneSql, statement -> statement.setString(1, id.value()), SqlRunHistory::toRun));
        } catch (RuntimeException unreadable) {
            logger.error("Cannot read the run {}", id, unreadable);
            return Optional.empty();
        }
    }

    @Override
    public void closeInterrupted() {
        try {
            database.inTransaction(sql -> sql.update(closeRunningSql, statement -> {
                statement.setString(1, RunState.FAILED.name());
                statement.setString(2, "the server stopped while this run was in flight");
                statement.setString(3, RunState.RUNNING.name());
            }));
        } catch (RuntimeException unwritable) {
            logger.error("Cannot close the runs that were interrupted", unwritable);
        }
    }

    private static RunRecord toRun(ResultSet row) throws SQLException {
        long ended = row.getLong("ended_at");
        String detail = row.getString("detail");
        List<StorageId> storages = new ArrayList<>();
        for (String storage : COMMAS.split(row.getString("storages"), -1)) {
            if (!storage.isBlank()) {
                storages.add(new StorageId(storage.trim()));
            }
        }
        return new RunRecord(
                new BackupId(row.getString("id")),
                new SetName(row.getString("set_name")),
                Instant.ofEpochMilli(row.getLong("started_at")),
                ended == 0L ? null : Instant.ofEpochMilli(ended),
                RunState.valueOf(row.getString("state")),
                row.getLong("bytes"),
                storages,
                detail == null || detail.isBlank() ? null : detail);
    }

    private static String join(List<StorageId> storages) {
        StringBuilder out = new StringBuilder();
        for (StorageId storage : storages) {
            out.append(out.isEmpty() ? "" : ",").append(storage.value());
        }
        return out.toString();
    }

    private static String cut(@Nullable String detail) {
        String value = String.valueOf(detail);
        return value.length() <= 500 ? value : value.substring(0, 497) + "...";
    }
}
