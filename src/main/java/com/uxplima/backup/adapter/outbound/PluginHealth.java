package com.uxplima.backup.adapter.outbound;

import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

import com.uxplima.backup.application.message.Keys;
import com.uxplima.uxmlib.health.HealthCheck;
import com.uxplima.uxmlib.health.HealthResult;

public final class PluginHealth {

    private PluginHealth() {}

    public static HealthCheck storage(BooleanSupplier answers, Supplier<String> where) {
        return check(
                "storage",
                () -> answers.getAsBoolean()
                        ? HealthResult.ok(Keys.DOCTOR_STORAGE_ANSWERED, "where", where.get())
                        : HealthResult.fail(Keys.DOCTOR_STORAGE_SILENT));
    }

    public static HealthCheck content(IntSupplier read) {
        return check("content", () -> {
            int count = read.getAsInt();
            return count == 0
                    ? HealthResult.fail(Keys.DOCTOR_CONTENT_NONE)
                    : HealthResult.ok(Keys.DOCTOR_CONTENT_READ, "count", count);
        });
    }

    public static HealthCheck windows(java.util.function.IntSupplier read) {
        return check("windows", () -> {
            int count = read.getAsInt();
            return count == 0
                    ? HealthResult.fail(Keys.DOCTOR_WINDOWS_NONE)
                    : HealthResult.ok(Keys.DOCTOR_WINDOWS_READ, "count", count);
        });
    }

    public static HealthCheck placeholders(java.util.function.BooleanSupplier published) {
        return check(
                "placeholders",
                () -> published.getAsBoolean()
                        ? HealthResult.ok(Keys.DOCTOR_PLACEHOLDERS_PUBLISHED)
                        : HealthResult.warn(Keys.DOCTOR_PLACEHOLDERS_ABSENT));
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
