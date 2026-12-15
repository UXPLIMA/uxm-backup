package com.uxplima.backup.adapter.outbound;

import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

import com.uxplima.uxmlib.health.HealthCheck;
import com.uxplima.uxmlib.health.HealthResult;

public final class PluginHealth {

    private PluginHealth() {}

    public static HealthCheck storage(BooleanSupplier answers, Supplier<String> where) {
        return check(
                "storage",
                () -> answers.getAsBoolean()
                        ? HealthResult.ok(where.get())
                        : HealthResult.fail("the storage did not answer: no run history can be read or written"));
    }

    public static HealthCheck content(IntSupplier read) {
        return check("content", () -> {
            int count = read.getAsInt();
            return count == 0
                    ? HealthResult.fail(
                            "nothing was read: a backup plugin with no storage has nowhere to put an archive")
                    : HealthResult.ok(count + " read");
        });
    }

    public static HealthCheck windows(java.util.function.IntSupplier read) {
        return check("windows", () -> {
            int count = read.getAsInt();
            return count == 0
                    ? HealthResult.fail("no window was read: nothing this plugin draws can open")
                    : HealthResult.ok(count + " read");
        });
    }

    public static HealthCheck placeholders(java.util.function.BooleanSupplier published) {
        return check(
                "placeholders",
                () -> published.getAsBoolean()
                        ? HealthResult.ok("published")
                        : HealthResult.warn("PlaceholderAPI is not on this server, so our placeholders publish"
                                + " nothing: every other part of the plugin works"));
    }

    private static HealthCheck check(String name, Supplier<HealthResult> answer) {
        return new HealthCheck() {

            @Override
            public String name() {
                return name;
            }

            @Override
            public HealthResult check() {
                return answer.get();
            }
        };
    }
}
