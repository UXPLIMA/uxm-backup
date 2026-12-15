package com.uxplima.backup.adapter.outbound.storage;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

import com.uxplima.backup.application.port.BackupStorage;
import com.uxplima.backup.domain.ArchiveInfo;
import com.uxplima.backup.domain.BackupId;
import com.uxplima.backup.domain.Retention;
import com.uxplima.backup.domain.StorageId;
import org.apache.commons.net.ftp.FTPFile;
import org.apache.commons.net.ftp.FTPReply;
import org.apache.commons.net.ftp.FTPSClient;

public final class FtpsStorage implements BackupStorage {

    private static final Pattern SLASHES = Pattern.compile("/");

    private final StorageId id;
    private final Retention retention;
    private final String host;
    private final int port;
    private final String username;
    private final String password;
    private final String folder;
    private final boolean implicit;
    private final boolean passive;
    private final int timeoutMillis;

    public FtpsStorage(StorageId id, Retention retention, StorageSettings settings) {
        this.id = Objects.requireNonNull(id, "id");
        this.retention = Objects.requireNonNull(retention, "retention");
        Objects.requireNonNull(settings, "settings");
        this.host = settings.need("host");
        this.port = settings.getInt("port", 21);
        this.username = settings.need("username");
        this.password = settings.get("password", "");
        this.folder = settings.get("folder", "backups").trim();
        this.implicit = settings.getBoolean("implicit-tls", false);
        this.passive = settings.getBoolean("passive", true);
        this.timeoutMillis = settings.getInt("timeout-seconds", 30) * 1000;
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
    public void put(Path archive, BackupId backup) throws IOException {
        FTPSClient client = open();
        try {
            makeFolder(client);
            try (InputStream in = Files.newInputStream(archive)) {
                String part = backup.fileName() + ".part";
                if (!client.storeFile(part, in)) {
                    throw new IOException("the server refused the upload: " + client.getReplyString());
                }
                client.deleteFile(backup.fileName());
                client.rename(part, backup.fileName());
            }
        } finally {
            close(client);
        }
    }

    @Override
    public List<ArchiveInfo> list() throws IOException {
        FTPSClient client = open();
        try {
            if (!client.changeWorkingDirectory(folder)) {
                return List.of();
            }
            List<ArchiveInfo> found = new ArrayList<>();
            for (FTPFile file : client.listFiles()) {
                Optional<BackupId> backup = BackupId.ofFileName(file.getName());
                if (backup.isEmpty() || !file.isFile()) {
                    continue;
                }
                Instant at =
                        backup.get().at().orElseGet(() -> file.getTimestamp().toInstant());
                found.add(new ArchiveInfo(backup.get(), file.getSize(), at));
            }
            found.sort(null);
            return List.copyOf(found);
        } finally {
            close(client);
        }
    }

    @Override
    public Optional<Path> fetch(BackupId backup, Path target) throws IOException {
        Path parent = target.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        FTPSClient client = open();
        try {
            if (!client.changeWorkingDirectory(folder)) {
                return Optional.empty();
            }
            try (OutputStream out = Files.newOutputStream(target)) {
                if (!client.retrieveFile(backup.fileName(), out)) {
                    return Optional.empty();
                }
            }
            return Optional.of(target);
        } finally {
            close(client);
        }
    }

    @Override
    public void delete(BackupId backup) throws IOException {
        FTPSClient client = open();
        try {
            if (client.changeWorkingDirectory(folder)) {
                client.deleteFile(backup.fileName());
            }
        } finally {
            close(client);
        }
    }

    @Override
    public boolean isReachable() {
        try {
            FTPSClient client = open();
            close(client);
            return true;
        } catch (IOException unreachable) {
            return false;
        }
    }

    private FTPSClient open() throws IOException {
        FTPSClient client = new FTPSClient(implicit);
        client.setConnectTimeout(timeoutMillis);
        client.setDefaultTimeout(timeoutMillis);
        client.connect(host, port);
        if (!FTPReply.isPositiveCompletion(client.getReplyCode())) {
            client.disconnect();
            throw new IOException("the server refused the connection: " + client.getReplyString());
        }
        if (!client.login(username, password)) {
            client.disconnect();
            throw new IOException("the server refused the login for " + username);
        }
        client.setFileType(FTPSClient.BINARY_FILE_TYPE);
        client.execPROT("P");
        if (passive) {
            client.enterLocalPassiveMode();
        }
        return client;
    }

    private void makeFolder(FTPSClient client) throws IOException {
        StringBuilder walked = new StringBuilder();
        for (String part : SLASHES.split(folder, -1)) {
            if (part.isEmpty()) {
                continue;
            }
            walked.append(walked.isEmpty() ? "" : "/").append(part);
            client.makeDirectory(walked.toString());
        }
        client.changeWorkingDirectory(folder);
    }

    private static void close(FTPSClient client) {
        try {
            if (client.isConnected()) {
                client.logout();
                client.disconnect();
            }
        } catch (IOException whileClosing) {
            // ignored
        }
    }
}
