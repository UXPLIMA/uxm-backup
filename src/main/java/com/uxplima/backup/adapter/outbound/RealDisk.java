package com.uxplima.backup.adapter.outbound;

import java.io.IOException;
import java.nio.file.FileStore;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Objects;

import com.uxplima.backup.application.port.Disk;
import com.uxplima.backup.domain.Excludes;

public final class RealDisk implements Disk {

    @Override
    public long usableBytes(Path path) {
        Objects.requireNonNull(path, "path");
        try {
            Path existing = path;
            while (existing != null && !Files.exists(existing)) {
                existing = existing.getParent();
            }
            if (existing == null) {
                return 0L;
            }
            FileStore store = Files.getFileStore(existing);
            return store.getUsableSpace();
        } catch (IOException cannotRead) {
            return 0L;
        }
    }

    @Override
    public long sizeOf(Path root, Excludes excludes) {
        Objects.requireNonNull(root, "root");
        Objects.requireNonNull(excludes, "excludes");
        if (!Files.exists(root)) {
            return 0L;
        }
        Counter counter = new Counter(root, excludes);
        try {
            Files.walkFileTree(root, counter);
        } catch (IOException cannotWalk) {
            // ignored
        }
        return counter.total;
    }

    private static final class Counter extends SimpleFileVisitor<Path> {

        private final Path root;
        private final Excludes excludes;
        private long total;

        private Counter(Path root, Excludes excludes) {
            this.root = root;
            this.excludes = excludes;
        }

        @Override
        public FileVisitResult preVisitDirectory(Path directory, BasicFileAttributes attributes) {
            return excludes.excludes(relative(directory)) ? FileVisitResult.SKIP_SUBTREE : FileVisitResult.CONTINUE;
        }

        @Override
        public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) {
            if (attributes.isRegularFile() && !excludes.excludes(relative(file))) {
                total += attributes.size();
            }
            return FileVisitResult.CONTINUE;
        }

        @Override
        public FileVisitResult visitFileFailed(Path file, IOException failed) {
            return FileVisitResult.CONTINUE;
        }

        private String relative(Path path) {
            return root.relativize(path).toString().replace('\\', '/');
        }
    }
}
