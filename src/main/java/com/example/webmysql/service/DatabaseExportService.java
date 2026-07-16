package com.example.webmysql.service;

import java.io.IOException;
import java.io.OutputStream;

public interface DatabaseExportService {
    DatabaseExportFile prepareExport(String connectionId, String databaseName);

    void writeExport(DatabaseExportFile exportFile, OutputStream outputStream) throws IOException;
}
