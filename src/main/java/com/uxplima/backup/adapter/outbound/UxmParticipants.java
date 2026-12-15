package com.uxplima.backup.adapter.outbound;

import java.time.Duration;
import java.util.List;
import java.util.Objects;

import com.uxplima.backup.application.port.Participants;
import com.uxplima.uxmlib.backup.BackupParticipants;
import com.uxplima.uxmlib.scheduler.Scheduler;

public final class UxmParticipants implements Participants {

    private final Scheduler scheduler;

    public UxmParticipants(Scheduler scheduler) {
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
    }

    @Override
    public List<String> prepare(Duration timeout) {
        Objects.requireNonNull(timeout, "timeout");
        return BackupParticipants.prepareAll(timeout, scheduler::global);
    }

    public List<String> listening() {
        return BackupParticipants.listening();
    }
}
