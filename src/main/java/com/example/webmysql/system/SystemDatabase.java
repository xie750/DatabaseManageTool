package com.example.webmysql.system;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

@Component
public class SystemDatabase {
    private final String databasePath;

    public SystemDatabase(@Value("${webmysql.system-db.path:data/webmysql-system.db}") String databasePath) {
        this.databasePath = databasePath;
    }

    @PostConstruct
    public void initialize() throws Exception {
        Path path = Path.of(databasePath);
        Path parent = path.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        try (Connection connection = getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("PRAGMA foreign_keys = ON");
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS sql_history (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        connection_key TEXT NOT NULL,
                        connection_id TEXT NOT NULL,
                        sql TEXT NOT NULL,
                        executed_at TEXT NOT NULL,
                        affected_rows INTEGER DEFAULT 0,
                        elapsed_ms INTEGER DEFAULT 0,
                        success INTEGER DEFAULT 1,
                        error TEXT
                    )
                    """);
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS saved_query (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        connection_key TEXT NOT NULL,
                        database_name TEXT NOT NULL,
                        name TEXT NOT NULL,
                        sql_text TEXT NOT NULL,
                        created_at TEXT NOT NULL,
                        updated_at TEXT NOT NULL,
                        UNIQUE(connection_key, database_name, name)
                    )
                    """);
            ensureColumn(statement, "sql_history", "connection_key", "TEXT");
            ensureColumn(statement, "sql_history", "connection_id", "TEXT");
            ensureColumn(statement, "saved_query", "connection_key", "TEXT");
            ensureColumn(statement, "saved_query", "database_name", "TEXT");
            ensureColumn(statement, "saved_query", "name", "TEXT");
            ensureColumn(statement, "saved_query", "sql_text", "TEXT");
            ensureColumn(statement, "saved_query", "created_at", "TEXT");
            ensureColumn(statement, "saved_query", "updated_at", "TEXT");
            statement.executeUpdate("""
                    CREATE INDEX IF NOT EXISTS idx_sql_history_connection_executed
                    ON sql_history (connection_key, executed_at DESC)
                    """);
            statement.executeUpdate("""
                    CREATE INDEX IF NOT EXISTS idx_saved_query_scope
                    ON saved_query (connection_key, database_name, updated_at DESC)
                    """);
        }
    }

    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection("jdbc:sqlite:" + databasePath);
    }

    private void ensureColumn(Statement statement, String tableName, String columnName, String columnDefinition)
            throws SQLException {
        try (var rs = statement.executeQuery("PRAGMA table_info(" + tableName + ")")) {
            while (rs.next()) {
                if (columnName.equalsIgnoreCase(rs.getString("name"))) {
                    return;
                }
            }
        }
        statement.executeUpdate("ALTER TABLE " + tableName + " ADD COLUMN " + columnName + " " + columnDefinition);
    }
}
