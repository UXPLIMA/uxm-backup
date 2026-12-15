package com.uxplima.backup.application.port;

import java.nio.file.Path;

public interface LocalFiles {

    boolean exists(Path path);

    void moveAside(Path target, Path aside) throws Exception;

    void moveInto(Path from, Path to) throws Exception;

    void removeWorkTree(Path path) throws Exception;
}
