package com.uxplima.backup.application.port;

import java.nio.file.Path;
import java.util.Map;

public interface ServerFacts {

    String version();

    String platform();

    Map<String, String> plugins();

    Path serverDirectory();

    Path worldFolder(String name);

    int onlinePlayers();
}
