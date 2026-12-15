package com.uxplima.backup.adapter.outbound;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import org.bukkit.Server;
import org.bukkit.World;

import com.uxplima.backup.application.port.WorldControl;
import com.uxplima.uxmlib.scheduler.Scheduler;

public final class PaperWorldControl implements WorldControl {

    private final Server server;
    private final Scheduler scheduler;

    public PaperWorldControl(Server server, Scheduler scheduler) {
        this.server = Objects.requireNonNull(server, "server");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
    }

    @Override
    public void heldStill(List<String> worlds, Work work) throws Exception {
        Objects.requireNonNull(worlds, "worlds");
        Objects.requireNonNull(work, "work");

        List<World> held = new ArrayList<>();
        for (String name : worlds) {
            World world = server.getWorld(name);
            if (world != null && world.isAutoSave()) {
                held.add(world);
            }
        }
        onTheServerThread(() -> {
            for (World world : held) {
                world.setAutoSave(false);
                world.save();
            }
        });
        try {
            work.run();
        } finally {
            onTheServerThread(() -> {
                for (World world : held) {
                    world.setAutoSave(true);
                }
            });
        }
    }

    private void onTheServerThread(Runnable task) throws Exception {
        CompletableFuture<Void> done = new CompletableFuture<>();
        scheduler.global(() -> {
            try {
                task.run();
                done.complete(null);
            } catch (RuntimeException failed) {
                done.completeExceptionally(failed);
            }
        });
        done.get(60, TimeUnit.SECONDS);
    }
}
