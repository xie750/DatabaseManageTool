package com.example.webmysql.service;

public class DatabaseExportFile {
    private final String connectionId;
    private final String databaseName;
    private final String filename;

    public DatabaseExportFile(String connectionId, String databaseName, String filename) {
        this.connectionId = connectionId;
        this.databaseName = databaseName;
        this.filename = filename;
    }

    public String getConnectionId() {
        return connectionId;
    }

    public String getDatabaseName() {
        return databaseName;
    }

    public String getFilename() {
        return filename;
    }
}
