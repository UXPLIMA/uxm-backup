package com.uxplima.backup.application;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PassphraseTest {

    @Test
    void theHashThePluginPrintsMatchesOnlyItsPassphrase() {
        Passphrase stored = Passphrase.of(Passphrase.hash("correct horse"));

        assertThat(stored.isSet()).isTrue();
        assertThat(stored.matches("correct horse")).isTrue();
        assertThat(stored.matches("correct horsE")).isFalse();
    }

    @Test
    void anEmptyOrHandWrittenValueNeverMatches() {
        assertThat(Passphrase.of("").isSet()).isFalse();
        assertThat(Passphrase.of("").matches("")).isFalse();
        assertThat(Passphrase.of("correct horse").matches("correct horse")).isFalse();
        assertThat(Passphrase.of("pbkdf2-sha256:10:@@:@@").matches("x")).isFalse();
    }

    @Test
    void theSameRunTwiceGivesTwoDifferentHashes() {
        assertThat(Passphrase.hash("same")).isNotEqualTo(Passphrase.hash("same"));
    }
}
