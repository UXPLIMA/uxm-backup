package com.uxplima.backup.adapter.inbound.schedule;

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.bukkit.Server;
import org.bukkit.World;

import com.uxplima.backup.adapter.outbound.PluginSettings;
import com.uxplima.backup.application.RunBackup;
import com.uxplima.backup.domain.BackupSet;
import org.slf4j.Logger;

public final class ShutdownBackup {

    private final PluginSettings settings;
    private final Server server;
    private final RunBackup runBackup;
    private final Logger logger;

    public ShutdownBackup(PluginSettings settings, Server server, RunBackup runBackup, Logger logger) {
        this.settings = Objects.requireNonNull(settings, "settings");
        this.server = Objects.requireNonNull(server, "server");
        this.runBackup = Objects.requireNonNull(runBackup, "runBackup");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    public void runIfWanted() {
        PluginSettings.Shutdown shutdown = settings.current().shutdown();
        if (!shutdown.enabled()) {
            return;
        }
        Optional<BackupSet> set = settings.current().set(shutdown.set());
        if (set.isEmpty()) {
            logger.warn("The shutdown backup names a set that does not exist: {}", shutdown.set());
            return;
        }

        List<String> worlds = set.get().worlds();
        held(worlds, false);
        try {
            Thread worker = new Thread(() -> runBackup.run(set.get()), "uxmbackup-shutdown");
            worker.setDaemon(true);
            worker.start();
            worker.join(Duration.ofSeconds(shutdown.limit().toSeconds()).toMillis());
            if (worker.isAlive()) {
                logger.warn(
                        "The shutdown backup did not finish in {}. The server carries on stopping.", shutdown.limit());
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } finally {
            held(worlds, true);
        }
    }

    private void held(List<String> worlds, boolean autoSave) {
        for (String name : worlds) {
            World world = server.getWorld(name);
            if (world == null) {
                continue;
            }
            world.setAutoSave(autoSave);
            if (!autoSave) {
                world.save();
            }
        }
    }
}
