package com.uxplima.backup.application.port;

import java.nio.file.Path;

import com.uxplima.backup.domain.Manifest;

public interface Archives {

    ArchiveWriter create(Path target) throws Exception;

    Manifest manifestOf(Path archive) throws Exception;

    VerifyReport verify(Path archive) throws Exception;

    void extract(Path archive, Path target) throws Exception;
}
