package com.uxplima.backup.adapter.inbound.gui;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import org.bukkit.entity.Player;

import com.uxplima.backup.application.message.Keys;
import com.uxplima.uxmlib.common.Log;
import com.uxplima.uxmlib.menu.Menus;
import com.uxplima.uxmlib.menu.spec.MenuSpec;
import com.uxplima.uxmlib.menu.spec.MenuSpecs;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.Nullable;

public final class Windows {

    private final Menus menus;
    private final Messages messages;
    private final Path dataFolder;
    private final Log log;
    private final List<String> registered = new ArrayList<>();

    public Windows(Menus menus, Messages messages, Path dataFolder, Log log) {
        this.menus = Objects.requireNonNull(menus, "menus");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.dataFolder = Objects.requireNonNull(dataFolder, "dataFolder");
        this.log = Objects.requireNonNull(log, "log");
    }

    public void read(String id, int rows) {
        Objects.requireNonNull(id, "id");
        String resource = "menus/" + id + ".conf";
        if (!Files.isRegularFile(dataFolder.resolve(resource))) {
            menus.unregisterSpec(id);
            registered.remove(id);
            return;
        }
        menus.registerSpec(id, MenuSpecs.loadOrBundled(resource, dataFolder, rows, log));
        if (!registered.contains(id)) {
            registered.add(id);
        }
    }

    public void open(Player viewer, String id, @Nullable Object subject) {
        Objects.requireNonNull(viewer, "viewer");
        Objects.requireNonNull(id, "id");
        if (menus.registeredSpec(id).isEmpty()) {
            messages.send(viewer, Keys.MENU_MISSING, Text.placeholder("menu", id));
            return;
        }
        menus.open(viewer, id, subject);
    }

    public static List<String> overwritten(MenuSpec spec) {
        Objects.requireNonNull(spec, "spec");
        Set<Integer> paged = new LinkedHashSet<>();
        spec.items().values().stream()
                .filter(item -> item.list().isPresent())
                .forEach(item -> paged.addAll(item.slots().slots()));
        List<String> found = new ArrayList<>();
        spec.items().forEach((name, item) -> {
            if (item.list().isEmpty()
                    && item.view().requirements().isEmpty()
                    && item.priority() > 1
                    && item.slots().slots().stream().anyMatch(paged::contains)) {
                found.add(name);
            }
        });
        return List.copyOf(found);
    }

    public List<MenuSpec> specs() {
        List<MenuSpec> found = new ArrayList<>();
        for (String id : registered) {
            menus.registeredSpec(id).ifPresent(found::add);
        }
        return List.copyOf(found);
    }
}
