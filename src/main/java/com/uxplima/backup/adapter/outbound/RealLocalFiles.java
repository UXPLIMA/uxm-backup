package com.uxplima.backup.adapter.outbound;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Objects;

import com.uxplima.backup.application.port.LocalFiles;

public final class RealLocalFiles implements LocalFiles {

    private final Path workDirectory;

    public RealLocalFiles(Path workDirectory) {
        this.workDirectory = Objects.requireNonNull(workDirectory, "workDirectory")
                .toAbsolutePath()
                .normalize();
    }

    @Override
    public boolean exists(Path path) {
        return Files.exists(Objects.requireNonNull(path, "path"));
    }

    @Override
    public void moveAside(Path target, Path aside) throws IOException {
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(aside, "aside");
        if (Files.exists(aside)) {
            throw new IOException("something already stands where the old data would go: " + aside);
        }
        Files.move(target, aside, StandardCopyOption.ATOMIC_MOVE);
    }

    @Override
    public void moveInto(Path from, Path to) throws IOException {
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");
        Path parent = to.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        try {
            Files.move(from, to, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException cannotRename) {
            copyTree(from, to);
            removeWorkTree(from);
        }
    }

    @Override
    public void removeWorkTree(Path path) throws IOException {
        Objects.requireNonNull(path, "path");
        Path target = path.toAbsolutePath().normalize();
        if (!target.startsWith(workDirectory)) {
            throw new IOException("this plugin only removes what it wrote itself, and that is not: " + target);
        }
        if (!Files.exists(target)) {
            return;
        }
        Files.walkFileTree(target, new SimpleFileVisitor<Path>() {

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
                Files.deleteIfExists(file);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult postVisitDirectory(Path directory, IOException failed) throws IOException {
                Files.deleteIfExists(directory);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    private static void copyTree(Path from, Path to) throws IOException {
        Files.walkFileTree(from, new SimpleFileVisitor<Path>() {

            @Override
            public FileVisitResult preVisitDirectory(Path directory, BasicFileAttributes attributes)
                    throws IOException {
                Files.createDirectories(to.resolve(from.relativize(directory).toString()));
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
                Files.copy(file, to.resolve(from.relativize(file).toString()), StandardCopyOption.REPLACE_EXISTING);
                return FileVisitResult.CONTINUE;
            }
        });
    }
}
