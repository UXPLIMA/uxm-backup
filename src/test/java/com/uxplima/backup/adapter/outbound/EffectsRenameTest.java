package com.uxplima.backup.adapter.outbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import com.uxplima.uxmlib.config.HoconConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EffectsRenameTest {

    @TempDir
    Path folder;

    @Test
    void theOperatorsMomentsMoveToEffects() throws IOException {
        Path file = folder.resolve("config.conf");
        Files.writeString(file, "moments {\n  failed = [\"[broadcast] it broke\"]\n}\n");

        boolean changed = PluginSettings.bringUpToDate(file, getClass().getClassLoader());

        HoconConfig config = HoconConfig.load(file);
        assertThat(changed).isTrue();
        assertThat(config.nodeAt("moments").virtual()).isTrue();
        assertThat(config.getList("effects.failed", String.class)).containsExactly("[broadcast] it broke");
        assertThat(new PluginSettings(file).current().moments().failed()).containsExactly("[broadcast] it broke");
    }

    @Test
    void aFileWithEffectsAlreadyKeepsThem() throws IOException {
        Path file = folder.resolve("config.conf");
        Files.writeString(file, "effects {\n  done = [\"[console] say done\"]\n}\nmoments {\n  done = []\n}\n");

        PluginSettings.bringUpToDate(file, getClass().getClassLoader());

        assertThat(HoconConfig.load(file).getList("effects.done", String.class)).containsExactly("[console] say done");
    }
}
