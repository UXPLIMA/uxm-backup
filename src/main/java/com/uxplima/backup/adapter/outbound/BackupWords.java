package com.uxplima.backup.adapter.outbound;

import java.util.Objects;

import com.uxplima.backup.application.message.Keys;
import com.uxplima.backup.domain.RestoreItem;
import com.uxplima.backup.domain.RunState;

public final class BackupWords {

    private BackupWords() {}

    public static Keys of(RunState state) {
        return switch (Objects.requireNonNull(state, "state")) {
            case RUNNING -> Keys.WORD_STATE_RUNNING;
            case DONE -> Keys.WORD_STATE_DONE;
            case PARTIAL -> Keys.WORD_STATE_PARTIAL;
            case FAILED -> Keys.WORD_STATE_FAILED;
            case REFUSED -> Keys.WORD_STATE_REFUSED;
        };
    }

    public static Keys of(RestoreItem.Kind kind) {
        return switch (Objects.requireNonNull(kind, "kind")) {
            case WORLD -> Keys.WORD_KIND_WORLD;
            case FILES -> Keys.WORD_KIND_FILES;
            case DATABASE -> Keys.WORD_KIND_DATABASE;
        };
    }
}
