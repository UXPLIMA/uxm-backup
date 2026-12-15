package com.uxplima.backup.application.port;

import java.nio.file.Path;

import com.uxplima.backup.domain.SourceSpec;

public interface DatabaseDumps {

    Path dump(SourceSpec.Database source, Path workDirectory) throws Exception;
}
