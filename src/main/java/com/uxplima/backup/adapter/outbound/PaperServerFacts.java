package com.uxplima.backup.adapter.outbound;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;

import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;

import com.uxplima.backup.application.port.ServerFacts;

public final class PaperServerFacts implements ServerFacts, Listener {

    private final Server server;
    private final Path serverDirectory;
    private final AtomicInteger online = new AtomicInteger();

    public PaperServerFacts(Server server, Path serverDirectory) {
        this.server = Objects.requireNonNull(server, "server");
        this.serverDirectory = Objects.requireNonNull(serverDirectory, "serverDirectory")
                .toAbsolutePath()
                .normalize();
    }

    public void seed() {
        online.set(server.getOnlinePlayers().size());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onJoin(PlayerJoinEvent joined) {
        Objects.requireNonNull(joined, "joined");
        online.incrementAndGet();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent left) {
        Objects.requireNonNull(left, "left");
        online.updateAndGet(count -> Math.max(0, count - 1));
    }

    @Override
    public String version() {
        return server.getVersion();
    }

    @Override
    public String platform() {
        return server.getName();
    }

    @Override
    public Map<String, String> plugins() {
        Map<String, String> found = new LinkedHashMap<>();
        for (Plugin plugin : server.getPluginManager().getPlugins()) {
            found.put(plugin.getName(), plugin.getPluginMeta().getVersion());
        }
        return Map.copyOf(found);
    }

    @Override
    public Path serverDirectory() {
        return serverDirectory;
    }

    @Override
    public Path worldFolder(String name) {
        Objects.requireNonNull(name, "name");
        World world = server.getWorld(name);
        return world == null
                ? serverDirectory.resolve(name)
                : world.getWorldFolder().toPath();
    }

    @Override
    public int onlinePlayers() {
        return online.get();
    }
}
