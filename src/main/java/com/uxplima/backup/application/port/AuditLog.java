package com.uxplima.backup.application.port;

public interface AuditLog {

    void wrote(String line);
}
