package com.uxplima.backup.application.port;

import java.time.Duration;
import java.util.List;

public interface Participants {

    List<String> prepare(Duration timeout);

    static Participants none() {
        return timeout -> List.of();
    }
}
