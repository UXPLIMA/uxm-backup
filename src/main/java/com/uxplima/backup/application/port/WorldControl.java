package com.uxplima.backup.application.port;

import java.util.List;

public interface WorldControl {

    @FunctionalInterface
    interface Work {
        void run() throws Exception;
    }

    void heldStill(List<String> worlds, Work work) throws Exception;

    static WorldControl none() {
        return (worlds, work) -> work.run();
    }
}
