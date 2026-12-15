package com.uxplima.backup.adapter.outbound.storage;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import javax.xml.parsers.DocumentBuilderFactory;

import com.uxplima.backup.application.port.BackupStorage;
import com.uxplima.backup.domain.ArchiveInfo;
import com.uxplima.backup.domain.BackupId;
import com.uxplima.backup.domain.Retention;
import com.uxplima.backup.domain.StorageId;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

public final class S3Storage implements BackupStorage {

    private final StorageId id;
    private final Retention retention;
    private final AwsSignature signature;
    private final URI endpoint;
    private final String bucket;
    private final String prefix;
    private final boolean pathStyle;
    private final HttpClient http;

    public S3Storage(StorageId id, Retention retention, StorageSettings settings) {
        this.id = Objects.requireNonNull(id, "id");
        this.retention = Objects.requireNonNull(retention, "retention");
        Objects.requireNonNull(settings, "settings");
        String region = settings.get("region", "us-east-1");
        this.signature = new AwsSignature(settings.need("access-key"), settings.need("secret-key"), region);
        this.bucket = settings.need("bucket");
        this.endpoint = URI.create(settings.get("endpoint", "https://s3." + region + ".amazonaws.com"));
        this.prefix = trim(settings.get("prefix", "backups"));
        this.pathStyle = settings.getBoolean("path-style", !endpoint.getHost().endsWith("amazonaws.com"));
        this.http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(settings.getInt("timeout-seconds", 30)))
                .build();
    }

    @Override
    public StorageId id() {
        return id;
    }

    @Override
    public Retention retention() {
        return retention;
    }

    @Override
    public void put(Path archive, BackupId backup) throws Exception {
        URI target = objectUri(key(backup));
        HttpResponse<Void> answer = send(
                HttpRequest.newBuilder(target).PUT(HttpRequest.BodyPublishers.ofFile(archive)),
                "PUT",
                target,
                AwsSignature.UNSIGNED,
                HttpResponse.BodyHandlers.discarding());
        if (answer.statusCode() >= 300) {
            throw new IOException("the bucket answered " + answer.statusCode() + " to the upload");
        }
    }

    @Override
    public List<ArchiveInfo> list() throws Exception {
        URI target = URI.create(bucketUri() + "?list-type=2&max-keys=1000&prefix="
                + URLEncoder.encode(prefix.isEmpty() ? "" : prefix + "/", StandardCharsets.UTF_8));
        HttpResponse<String> answer = send(
                HttpRequest.newBuilder(target).GET(),
                "GET",
                target,
                AwsSignature.hashOf(""),
                HttpResponse.BodyHandlers.ofString());
        if (answer.statusCode() >= 300) {
            return List.of();
        }
        List<ArchiveInfo> found = new ArrayList<>();
        for (Element contents : elements(answer.body(), "Contents")) {
            String objectKey = text(contents, "Key");
            String name = objectKey.substring(objectKey.lastIndexOf('/') + 1);
            Optional<BackupId> backup = BackupId.ofFileName(name);
            if (backup.isEmpty()) {
                continue;
            }
            long bytes = parseLong(text(contents, "Size"));
            Instant at = backup.get().at().orElseGet(() -> parseTime(text(contents, "LastModified")));
            found.add(new ArchiveInfo(backup.get(), bytes, at));
        }
        found.sort(null);
        return List.copyOf(found);
    }

    @Override
    public Optional<Path> fetch(BackupId backup, Path target) throws Exception {
        Path parent = target.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        URI uri = objectUri(key(backup));
        HttpResponse<Path> answer = send(
                HttpRequest.newBuilder(uri).GET(),
                "GET",
                uri,
                AwsSignature.hashOf(""),
                HttpResponse.BodyHandlers.ofFile(target));
        if (answer.statusCode() >= 300) {
            Files.deleteIfExists(target);
            return Optional.empty();
        }
        return Optional.of(target);
    }

    @Override
    public void delete(BackupId backup) throws Exception {
        URI uri = objectUri(key(backup));
        send(
                HttpRequest.newBuilder(uri).DELETE(),
                "DELETE",
                uri,
                AwsSignature.hashOf(""),
                HttpResponse.BodyHandlers.discarding());
    }

    @Override
    public boolean isReachable() {
        try {
            URI target = URI.create(bucketUri() + "?list-type=2&max-keys=1");
            HttpResponse<Void> answer = send(
                    HttpRequest.newBuilder(target).GET(),
                    "GET",
                    target,
                    AwsSignature.hashOf(""),
                    HttpResponse.BodyHandlers.discarding());
            return answer.statusCode() < 400;
        } catch (Exception unreachable) {
            Thread.interrupted();
            return false;
        }
    }

    private <T> HttpResponse<T> send(
            HttpRequest.Builder builder,
            String method,
            URI target,
            String payloadHash,
            HttpResponse.BodyHandler<T> handler)
            throws Exception {
        Map<String, String> headers = signature.headersFor(method, target, payloadHash, Instant.now());
        headers.forEach(builder::header);
        return http.send(builder.timeout(Duration.ofHours(6)).build(), handler);
    }

    private String key(BackupId backup) {
        return prefix.isEmpty() ? backup.fileName() : prefix + "/" + backup.fileName();
    }

    private String bucketUri() {
        String base = endpoint.toString().endsWith("/")
                ? endpoint.toString().substring(0, endpoint.toString().length() - 1)
                : endpoint.toString();
        if (pathStyle) {
            return base + "/" + bucket;
        }
        return base.replaceFirst("://", "://" + bucket + ".");
    }

    private URI objectUri(String objectKey) {
        return URI.create(bucketUri() + "/" + objectKey);
    }

    private static String trim(String value) {
        String trimmed = value.trim();
        while (trimmed.startsWith("/")) {
            trimmed = trimmed.substring(1);
        }
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed;
    }

    private static List<Element> elements(String xml, String name) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setExpandEntityReferences(false);
        NodeList nodes = factory.newDocumentBuilder()
                .parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)))
                .getElementsByTagNameNS("*", name);
        List<Element> found = new ArrayList<>();
        for (int index = 0; index < nodes.getLength(); index++) {
            found.add((Element) nodes.item(index));
        }
        return found;
    }

    private static String text(Element parent, String name) {
        NodeList nodes = parent.getElementsByTagNameNS("*", name);
        if (nodes.getLength() == 0) {
            return "";
        }
        String text = nodes.item(0).getTextContent();
        return text == null ? "" : text.trim();
    }

    private static long parseLong(String value) {
        try {
            return value.isEmpty() ? 0L : Long.parseLong(value);
        } catch (NumberFormatException notANumber) {
            return 0L;
        }
    }

    private static Instant parseTime(String value) {
        try {
            return Instant.parse(value);
        } catch (RuntimeException unreadable) {
            return Instant.EPOCH;
        }
    }
}
