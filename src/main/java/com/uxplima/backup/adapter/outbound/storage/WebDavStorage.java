package com.uxplima.backup.adapter.outbound.storage;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import javax.xml.parsers.DocumentBuilderFactory;

import com.uxplima.backup.application.port.BackupStorage;
import com.uxplima.backup.domain.ArchiveInfo;
import com.uxplima.backup.domain.BackupId;
import com.uxplima.backup.domain.Retention;
import com.uxplima.backup.domain.StorageId;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public final class WebDavStorage implements BackupStorage {

    private static final String PROPFIND_BODY = "<?xml version=\"1.0\"?><d:propfind xmlns:d=\"DAV:\"><d:prop>"
            + "<d:getcontentlength/><d:getlastmodified/></d:prop></d:propfind>";

    private final StorageId id;
    private final Retention retention;
    private final URI folder;
    private final String authorization;
    private final HttpClient http;

    public WebDavStorage(StorageId id, Retention retention, StorageSettings settings) {
        this.id = Objects.requireNonNull(id, "id");
        this.retention = Objects.requireNonNull(retention, "retention");
        Objects.requireNonNull(settings, "settings");
        String url = settings.need("url");
        this.folder = URI.create(url.endsWith("/") ? url : url + "/");
        String user = settings.get("username", "");
        String password = settings.get("password", "");
        this.authorization =
                "Basic " + Base64.getEncoder().encodeToString((user + ":" + password).getBytes(StandardCharsets.UTF_8));
        this.http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(settings.getInt("timeout-seconds", 30)))
                .followRedirects(HttpClient.Redirect.NORMAL)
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
        HttpResponse<Void> answer = http.send(
                request(folder.resolve(backup.fileName()))
                        .PUT(HttpRequest.BodyPublishers.ofFile(archive))
                        .build(),
                HttpResponse.BodyHandlers.discarding());
        if (answer.statusCode() >= 300) {
            throw new IOException("the server answered " + answer.statusCode() + " to the upload");
        }
    }

    @Override
    public List<ArchiveInfo> list() throws Exception {
        HttpResponse<String> answer = http.send(
                request(folder)
                        .header("Depth", "1")
                        .method("PROPFIND", HttpRequest.BodyPublishers.ofString(PROPFIND_BODY))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        if (answer.statusCode() >= 300) {
            return List.of();
        }
        List<ArchiveInfo> found = new ArrayList<>();
        for (Element response : responses(answer.body())) {
            String href = text(response, "href");
            String name = href.substring(href.lastIndexOf('/') + 1);
            Optional<BackupId> backup = BackupId.ofFileName(name);
            if (backup.isEmpty()) {
                continue;
            }
            long bytes = parseLong(text(response, "getcontentlength"));
            found.add(new ArchiveInfo(backup.get(), bytes, backup.get().at().orElse(Instant.EPOCH)));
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
        HttpResponse<Path> answer = http.send(
                request(folder.resolve(backup.fileName())).GET().build(), HttpResponse.BodyHandlers.ofFile(target));
        if (answer.statusCode() >= 300) {
            Files.deleteIfExists(target);
            return Optional.empty();
        }
        return Optional.of(target);
    }

    @Override
    public void delete(BackupId backup) throws Exception {
        http.send(request(folder.resolve(backup.fileName())).DELETE().build(), HttpResponse.BodyHandlers.discarding());
    }

    @Override
    public boolean isReachable() {
        try {
            HttpResponse<Void> answer = http.send(
                    request(folder)
                            .header("Depth", "0")
                            .method("PROPFIND", HttpRequest.BodyPublishers.ofString(PROPFIND_BODY))
                            .build(),
                    HttpResponse.BodyHandlers.discarding());
            return answer.statusCode() < 400;
        } catch (Exception unreachable) {
            Thread.interrupted();
            return false;
        }
    }

    private HttpRequest.Builder request(URI target) {
        return HttpRequest.newBuilder(target)
                .header("Authorization", authorization)
                .header("Content-Type", "application/xml")
                .timeout(Duration.ofHours(6));
    }

    private static List<Element> responses(String xml) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setExpandEntityReferences(false);
        NodeList nodes = factory.newDocumentBuilder()
                .parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)))
                .getElementsByTagNameNS("DAV:", "response");
        List<Element> found = new ArrayList<>();
        for (int index = 0; index < nodes.getLength(); index++) {
            found.add((Element) nodes.item(index));
        }
        return found;
    }

    private static String text(Element response, String name) {
        NodeList nodes = response.getElementsByTagNameNS("DAV:", name);
        if (nodes.getLength() == 0) {
            return "";
        }
        Node first = nodes.item(0);
        String text = first.getTextContent();
        return text == null ? "" : text.trim();
    }

    private static long parseLong(String value) {
        try {
            return value.isEmpty() ? 0L : Long.parseLong(value);
        } catch (NumberFormatException notANumber) {
            return 0L;
        }
    }
}
