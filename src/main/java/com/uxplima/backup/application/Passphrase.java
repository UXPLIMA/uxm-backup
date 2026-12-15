package com.uxplima.backup.application;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public final class Passphrase {

    private static final Pattern COLONS = Pattern.compile(":");

    private static final String ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final String MARK = "pbkdf2-sha256";
    private static final int ROUNDS = 210_000;
    private static final int KEY_BITS = 256;
    private static final int SALT_BYTES = 16;

    private final String stored;

    private Passphrase(String stored) {
        this.stored = stored;
    }

    public static Passphrase of(String stored) {
        return new Passphrase(Objects.requireNonNull(stored, "stored").trim());
    }

    public static String hash(String plain) {
        Objects.requireNonNull(plain, "plain");
        byte[] salt = new byte[SALT_BYTES];
        new SecureRandom().nextBytes(salt);
        byte[] key = derive(plain, salt, ROUNDS);
        Base64.Encoder encoder = Base64.getEncoder().withoutPadding();
        return MARK + ":" + ROUNDS + ":" + encoder.encodeToString(salt) + ":" + encoder.encodeToString(key);
    }

    public boolean isSet() {
        return stored.toLowerCase(Locale.ROOT).startsWith(MARK + ":");
    }

    public boolean matches(String plain) {
        Objects.requireNonNull(plain, "plain");
        if (!isSet()) {
            return false;
        }
        String[] parts = COLONS.split(stored, -1);
        if (parts.length != 4) {
            return false;
        }
        try {
            int rounds = Integer.parseInt(parts[1]);
            Base64.Decoder decoder = Base64.getDecoder();
            byte[] salt = decoder.decode(parts[2]);
            byte[] expected = decoder.decode(parts[3]);
            return MessageDigest.isEqual(expected, derive(plain, salt, rounds));
        } catch (RuntimeException unreadable) {
            return false;
        }
    }

    private static byte[] derive(String plain, byte[] salt, int rounds) {
        try {
            PBEKeySpec spec = new PBEKeySpec(plain.toCharArray(), salt, rounds, KEY_BITS);
            try {
                return SecretKeyFactory.getInstance(ALGORITHM)
                        .generateSecret(spec)
                        .getEncoded();
            } finally {
                spec.clearPassword();
            }
        } catch (Exception cannotHash) {
            throw new IllegalStateException("this java has no " + ALGORITHM, cannotHash);
        }
    }
}
