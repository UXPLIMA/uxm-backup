package com.uxplima.backup.adapter.outbound.database;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import com.uxplima.backup.domain.SourceSpec;

public final class ExternalDump {

    private static final Pattern SPACES = Pattern.compile("\\s+");

    private final boolean allowed;
    private final int timeoutSeconds;

    public ExternalDump(boolean allowed, int timeoutSeconds) {
        this.allowed = allowed;
        this.timeoutSeconds = timeoutSeconds;
    }

    public static ExternalDump off() {
        return new ExternalDump(false, 0);
    }

    void run(SourceSpec.Database source, Path target) throws IOException, InterruptedException {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(target, "target");
        String command = source.command();
        if (!allowed || command == null || command.isBlank()) {
            throw new IOException("this source names an external command, and external commands are off");
        }

        List<String> words = new ArrayList<>(List.of(SPACES.split(command.trim(), -1)));
        ProcessBuilder builder = new ProcessBuilder(words);
        builder.redirectOutput(target.toFile());
        builder.redirectErrorStream(false);
        Map<String, String> environment = builder.environment();
        environment.put("MYSQL_PWD", source.password());
        environment.put("PGPASSWORD", source.password());

        Process process = builder.start();
        if (!process.waitFor(timeoutSeconds, TimeUnit.SECONDS)) {
            process.destroyForcibly();
            throw new IOException("the command did not finish in " + timeoutSeconds + " seconds: " + command);
        }
        if (process.exitValue() != 0) {
            throw new IOException("the command ended with " + process.exitValue() + ": " + command);
        }
    }
}
