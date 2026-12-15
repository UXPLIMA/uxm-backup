package com.uxplima.backup.adapter.outbound.storage;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

import com.jcraft.jsch.ChannelSftp;
import com.jcraft.jsch.JSch;
import com.jcraft.jsch.Session;
import com.jcraft.jsch.SftpException;
import com.uxplima.backup.application.port.BackupStorage;
import com.uxplima.backup.domain.ArchiveInfo;
import com.uxplima.backup.domain.BackupId;
import com.uxplima.backup.domain.Retention;
import com.uxplima.backup.domain.StorageId;

public final class SftpStorage implements BackupStorage {

    private static final Pattern SLASHES = Pattern.compile("/");

    private final StorageId id;
    private final Retention retention;
    private final String host;
    private final int port;
    private final String username;
    private final String password;
    private final String keyFile;
    private final String keyPassphrase;
    private final String knownHosts;
    private final String folder;
    private final int timeoutMillis;

    public SftpStorage(StorageId id, Retention retention, StorageSettings settings) {
        this.id = Objects.requireNonNull(id, "id");
        this.retention = Objects.requireNonNull(retention, "retention");
        Objects.requireNonNull(settings, "settings");
        this.host = settings.need("host");
        this.port = settings.getInt("port", 22);
        this.username = settings.need("username");
        this.password = settings.get("password", "");
        this.keyFile = settings.get("key-file", "");
        this.keyPassphrase = settings.get("key-passphrase", "");
        this.knownHosts = settings.get("known-hosts", "");
        this.folder = trimSlash(settings.get("folder", "backups"));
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
    public void put(Path archive, BackupId backup) throws Exception {
        try (Sftp sftp = open()) {
            sftp.makeFolder(folder);
            try (InputStream in = Files.newInputStream(archive)) {
                String part = folder + "/" + backup.fileName() + ".part";
                String finished = folder + "/" + backup.fileName();
                sftp.channel().put(in, part);
                try {
                    sftp.channel().rm(finished);
                } catch (SftpException nothingThere) {
                    // ignored
                }
                sftp.channel().rename(part, finished);
            }
        }
    }

    @Override
    public List<ArchiveInfo> list() throws Exception {
        List<ArchiveInfo> found = new ArrayList<>();
        try (Sftp sftp = open()) {
            for (Object listed : sftp.channel().ls(folder)) {
                ChannelSftp.LsEntry entry = (ChannelSftp.LsEntry) listed;
                Optional<BackupId> backup = BackupId.ofFileName(entry.getFilename());
                if (backup.isEmpty()) {
                    continue;
                }
                Instant at = backup.get()
                        .at()
                        .orElseGet(() -> Instant.ofEpochSecond(entry.getAttrs().getMTime()));
                found.add(new ArchiveInfo(backup.get(), entry.getAttrs().getSize(), at));
            }
        } catch (SftpException noFolder) {
            return List.of();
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
        try (Sftp sftp = open();
                OutputStream out = Files.newOutputStream(target)) {
            sftp.channel().get(folder + "/" + backup.fileName(), out);
            return Optional.of(target);
        } catch (SftpException notThere) {
            Files.deleteIfExists(target);
            return Optional.empty();
        }
    }

    @Override
    public void delete(BackupId backup) throws Exception {
        try (Sftp sftp = open()) {
            sftp.channel().rm(folder + "/" + backup.fileName());
        } catch (SftpException notThere) {
            // ignored
        }
    }

    @Override
    public boolean isReachable() {
        try (Sftp sftp = open()) {
            sftp.channel().pwd();
            return true;
        } catch (Exception unreachable) {
            return false;
        }
    }

    private Sftp open() throws Exception {
        JSch jsch = new JSch();
        if (!knownHosts.isBlank()) {
            jsch.setKnownHosts(knownHosts);
        }
        if (!keyFile.isBlank()) {
            jsch.addIdentity(keyFile, keyPassphrase.isBlank() ? null : keyPassphrase.getBytes(StandardCharsets.UTF_8));
        }
        Session session = jsch.getSession(username, host, port);
        if (!password.isBlank()) {
            session.setPassword(password.getBytes(StandardCharsets.UTF_8));
        }
        session.setConfig("StrictHostKeyChecking", knownHosts.isBlank() ? "no" : "yes");
        session.connect(timeoutMillis);
        ChannelSftp channel = (ChannelSftp) session.openChannel("sftp");
        channel.connect(timeoutMillis);
        return new Sftp(session, channel);
    }

    private static String trimSlash(String path) {
        String value = path.trim();
        while (value.endsWith("/")) {
            value = value.substring(0, value.length() - 1);
        }
        return value.isEmpty() ? "." : value;
    }

    private record Sftp(Session session, ChannelSftp channel) implements AutoCloseable {

        void makeFolder(String path) {
            StringBuilder walked = new StringBuilder();
            for (String part : SLASHES.split(path, -1)) {
                if (part.isEmpty() || ".".equals(part)) {
                    continue;
                }
                walked.append(walked.isEmpty() ? "" : "/").append(part);
                try {
                    channel.mkdir(walked.toString());
                } catch (SftpException alreadyThere) {
                    // ignored
                }
            }
        }

        @Override
        public void close() {
            channel.disconnect();
            session.disconnect();
        }
    }
}
