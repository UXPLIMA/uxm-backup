package com.uxplima.backup.application.port;

import com.uxplima.backup.domain.RunRecord;

public interface RunMoments {

    void started(RunRecord run);

    void finished(RunRecord run);

    RunMoments NONE = new RunMoments() {

        @Override
        public void started(RunRecord run) {}

        @Override
        public void finished(RunRecord run) {}
    };
}
