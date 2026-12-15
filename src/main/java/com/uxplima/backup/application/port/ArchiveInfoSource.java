package com.uxplima.backup.application.port;

import java.util.List;

import com.uxplima.backup.domain.ArchiveInfo;

@FunctionalInterface
public interface ArchiveInfoSource {

    List<List<ArchiveInfo>> everything();
}
