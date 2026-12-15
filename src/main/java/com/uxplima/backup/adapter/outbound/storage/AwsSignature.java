package com.uxplima.backup.adapter.outbound.storage;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.regex.Pattern;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

final class AwsSignature {

    private static final Pattern AMPERSANDS = Pattern.compile("&");

    private static final String ALGORITHM = "AWS4-HMAC-SHA256";
    private static final DateTimeFormatter STAMP =
            DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'", Locale.ROOT).withZone(ZoneOffset.UTC);
    private static final DateTimeFormatter DAY =
            DateTimeFormatter.ofPattern("yyyyMMdd", Locale.ROOT).withZone(ZoneOffset.UTC);

    static final String UNSIGNED = "UNSIGNED-PAYLOAD";

    private final String accessKey;
    private final String secretKey;
    private final String region;

    AwsSignature(String accessKey, String secretKey, String region) {
        this.accessKey = Objects.requireNonNull(accessKey, "accessKey");
        this.secretKey = Objects.requireNonNull(secretKey, "secretKey");
        this.region = Objects.requireNonNull(region, "region");
    }

    Map<String, String> headersFor(String method, URI target, String payloadHash, Instant at) {
        String stamp = STAMP.format(at);
        String day = DAY.format(at);
        String host = target.getHost() + (target.getPort() < 0 ? "" : ":" + target.getPort());

        Map<String, String> signed = new TreeMap<>();
        signed.put("host", host);
        signed.put("x-amz-content-sha256", payloadHash);
        signed.put("x-amz-date", stamp);

        StringBuilder canonicalHeaders = new StringBuilder();
        StringBuilder signedNames = new StringBuilder();
        signed.forEach((name, value) -> {
            canonicalHeaders.append(name).append(':').append(value).append('\n');
            signedNames.append(signedNames.isEmpty() ? "" : ";").append(name);
        });

        String path = target.getRawPath() == null || target.getRawPath().isEmpty() ? "/" : target.getRawPath();
        String query = target.getRawQuery() == null ? "" : canonicalQuery(target.getRawQuery());
        String canonicalRequest =
                method + '\n' + path + '\n' + query + '\n' + canonicalHeaders + '\n' + signedNames + '\n' + payloadHash;

        String scope = day + "/" + region + "/s3/aws4_request";
        String toSign = ALGORITHM + '\n' + stamp + '\n' + scope + '\n' + hex(sha256(canonicalRequest));

        byte[] key = hmac(
                hmac(hmac(hmac(("AWS4" + secretKey).getBytes(StandardCharsets.UTF_8), day), region), "s3"),
                "aws4_request");
        String signature = hex(hmac(key, toSign));

        Map<String, String> headers = new LinkedHashMap<>(signed);
        headers.put(
                "Authorization",
                ALGORITHM + " Credential=" + accessKey + "/" + scope + ", SignedHeaders=" + signedNames + ", Signature="
                        + signature);
        return headers;
    }

    static String hashOf(String body) {
        return hex(sha256(body));
    }

    private static String canonicalQuery(String rawQuery) {
        Map<String, String> sorted = new TreeMap<>();
        for (String pair : AMPERSANDS.split(rawQuery, -1)) {
            int equals = pair.indexOf('=');
            if (equals < 0) {
                sorted.put(pair, "");
            } else {
                sorted.put(pair.substring(0, equals), pair.substring(equals + 1));
            }
        }
        StringBuilder out = new StringBuilder();
        sorted.forEach((name, value) ->
                out.append(out.isEmpty() ? "" : "&").append(name).append('=').append(value));
        return out.toString();
    }

    private static byte[] sha256(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (Exception impossible) {
            throw new IllegalStateException("this java has no SHA-256", impossible);
        }
    }

    private static byte[] hmac(byte[] key, String value) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return mac.doFinal(value.getBytes(StandardCharsets.UTF_8));
        } catch (Exception impossible) {
            throw new IllegalStateException("this java has no HmacSHA256", impossible);
        }
    }

    private static String hex(byte[] bytes) {
        return HexFormat.of().formatHex(bytes);
    }
}
