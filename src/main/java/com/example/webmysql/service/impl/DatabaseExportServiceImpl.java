package com.example.webmysql.service.impl;

import com.example.webmysql.common.BizException;
import com.example.webmysql.db.ConnectionContext;
import com.example.webmysql.db.ConnectionRegistry;
import com.example.webmysql.db.DbType;
import com.example.webmysql.service.DatabaseExportFile;
import com.example.webmysql.service.DatabaseExportService;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.Blob;
import java.sql.Clob;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Time;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Service
public class DatabaseExportServiceImpl implements DatabaseExportService {
    private static final int INSERT_BATCH_SIZE = 100;
    private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final ConnectionRegistry registry;

    public DatabaseExportServiceImpl(ConnectionRegistry registry) {
        this.registry = registry;
    }

    @Override
    public DatabaseExportFile prepareExport(String connectionId, String databaseName) {
        if (databaseName == null || databaseName.isBlank()) {
            throw new BizException("请选择要导出的数据库");
        }

        ConnectionContext context = registry.require(connectionId);
        if (context.getDbType() != DbType.MYSQL) {
            throw new BizException("当前仅支持导出 MySQL 数据库");
        }

        try (Connection connection = context.getDataSource().getConnection()) {
            requireDatabaseInfo(connection, databaseName);
            String filename = safeFilename(databaseName) + "-" + LocalDateTime.now().format(FILE_TIME) + ".sql";
            return new DatabaseExportFile(connectionId, databaseName, filename);
        } catch (SQLException ex) {
            throw new BizException("数据库导出失败：" + ex.getMessage());
        }
    }

    @Override
    public void writeExport(DatabaseExportFile exportFile, OutputStream outputStream) throws IOException {
        ConnectionContext context = registry.require(exportFile.getConnectionId());
        try (Connection connection = context.getDataSource().getConnection()) {
            Writer writer = new OutputStreamWriter(outputStream, StandardCharsets.UTF_8);
            exportMysqlDatabase(connection, exportFile.getDatabaseName(), writer);
            writer.flush();
        } catch (SQLException ex) {
            throw new IOException("数据库导出失败：" + ex.getMessage(), ex);
        }
    }

    private void exportMysqlDatabase(Connection connection, String databaseName, Writer writer) throws SQLException, IOException {
        DatabaseInfo databaseInfo = requireDatabaseInfo(connection, databaseName);
        writeHeader(writer, databaseName, databaseInfo);
        dumpTables(connection, writer, databaseName);
        dumpViews(connection, writer, databaseName);
        dumpRoutines(connection, writer, databaseName, "PROCEDURE");
        dumpRoutines(connection, writer, databaseName, "FUNCTION");
        dumpTriggers(connection, writer, databaseName);
        dumpEvents(connection, writer, databaseName);
        writer.write("SET FOREIGN_KEY_CHECKS = 1;\n");
    }

    private DatabaseInfo requireDatabaseInfo(Connection connection, String databaseName) throws SQLException {
        String sql = """
                SELECT DEFAULT_CHARACTER_SET_NAME, DEFAULT_COLLATION_NAME
                FROM information_schema.SCHEMATA
                WHERE SCHEMA_NAME = ?
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, databaseName);
            try (ResultSet rs = statement.executeQuery()) {
                if (rs.next()) {
                    return new DatabaseInfo(rs.getString(1), rs.getString(2));
                }
            }
        }
        throw new BizException("数据库不存在或无权限访问：" + databaseName);
    }

    private void writeHeader(Writer writer, String databaseName, DatabaseInfo databaseInfo) throws IOException {
        writer.write("-- WebMySQL SQL export\n");
        writer.write("-- Database: " + databaseName + "\n");
        writer.write("-- Exported at: " + LocalDateTime.now() + "\n\n");
        writer.write("SET NAMES utf8mb4;\n");
        writer.write("SET FOREIGN_KEY_CHECKS = 0;\n\n");
        writer.write("CREATE DATABASE IF NOT EXISTS " + quoteIdentifier(databaseName)
                + " DEFAULT CHARACTER SET " + databaseInfo.charset()
                + " COLLATE " + databaseInfo.collation() + ";\n");
        writer.write("USE " + quoteIdentifier(databaseName) + ";\n\n");
    }

    private void dumpTables(Connection connection, Writer writer, String databaseName) throws SQLException, IOException {
        List<String> tables = listObjects(connection, databaseName, "BASE TABLE");
        for (String table : tables) {
            writer.write("-- Table structure for " + table + "\n");
            writer.write("DROP TABLE IF EXISTS " + quoteIdentifier(table) + ";\n");
            writer.write(showCreate(connection, "TABLE", databaseName, table, 2));
            writer.write(";\n\n");
            dumpTableData(connection, writer, databaseName, table);
        }
    }

    private void dumpTableData(Connection connection, Writer writer, String databaseName, String tableName) throws SQLException, IOException {
        String fullTableName = quoteIdentifier(databaseName) + "." + quoteIdentifier(tableName);
        String sql = "SELECT * FROM " + fullTableName;
        try (Statement statement = connection.createStatement(ResultSet.TYPE_FORWARD_ONLY, ResultSet.CONCUR_READ_ONLY)) {
            statement.setFetchSize(Integer.MIN_VALUE);
            try (ResultSet rs = statement.executeQuery(sql)) {
                ResultSetMetaData metaData = rs.getMetaData();
                int columnCount = metaData.getColumnCount();
                String columnsSql = buildColumnList(metaData);
                List<String> rows = new ArrayList<>(INSERT_BATCH_SIZE);
                while (rs.next()) {
                    rows.add(buildRowValues(rs, columnCount));
                    if (rows.size() >= INSERT_BATCH_SIZE) {
                        writeInsert(writer, tableName, columnsSql, rows);
                        rows.clear();
                    }
                }
                if (!rows.isEmpty()) {
                    writeInsert(writer, tableName, columnsSql, rows);
                }
                writer.write("\n");
            }
        }
    }

    private String buildColumnList(ResultSetMetaData metaData) throws SQLException {
        List<String> columns = new ArrayList<>();
        for (int i = 1; i <= metaData.getColumnCount(); i++) {
            columns.add(quoteIdentifier(metaData.getColumnName(i)));
        }
        return String.join(", ", columns);
    }

    private String buildRowValues(ResultSet rs, int columnCount) throws SQLException, IOException {
        List<String> values = new ArrayList<>();
        for (int i = 1; i <= columnCount; i++) {
            values.add(toSqlLiteral(rs.getObject(i)));
        }
        return "(" + String.join(", ", values) + ")";
    }

    private void writeInsert(Writer writer, String tableName, String columnsSql, List<String> rows) throws IOException {
        writer.write("INSERT INTO " + quoteIdentifier(tableName) + " (" + columnsSql + ") VALUES\n");
        writer.write(String.join(",\n", rows));
        writer.write(";\n");
    }

    private void dumpViews(Connection connection, Writer writer, String databaseName) throws SQLException, IOException {
        List<String> views = listObjects(connection, databaseName, "VIEW");
        for (String view : views) {
            writer.write("-- View structure for " + view + "\n");
            writer.write("DROP VIEW IF EXISTS " + quoteIdentifier(view) + ";\n");
            writer.write(showCreate(connection, "VIEW", databaseName, view, 2));
            writer.write(";\n\n");
        }
    }

    private void dumpRoutines(Connection connection, Writer writer, String databaseName, String routineType) throws SQLException, IOException {
        String sql = """
                SELECT ROUTINE_NAME
                FROM information_schema.ROUTINES
                WHERE ROUTINE_SCHEMA = ? AND ROUTINE_TYPE = ?
                ORDER BY ROUTINE_NAME
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, databaseName);
            statement.setString(2, routineType);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    String name = rs.getString(1);
                    String createSql = showCreate(connection, routineType, databaseName, name, 3);
                    writeDelimitedObject(writer, routineType, name, createSql);
                }
            }
        }
    }

    private void dumpTriggers(Connection connection, Writer writer, String databaseName) throws SQLException, IOException {
        String sql = """
                SELECT TRIGGER_NAME
                FROM information_schema.TRIGGERS
                WHERE TRIGGER_SCHEMA = ?
                ORDER BY EVENT_OBJECT_TABLE, TRIGGER_NAME
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, databaseName);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    String name = rs.getString(1);
                    String createSql = showCreate(connection, "TRIGGER", databaseName, name, 3);
                    writeDelimitedObject(writer, "TRIGGER", name, createSql);
                }
            }
        }
    }

    private void dumpEvents(Connection connection, Writer writer, String databaseName) throws SQLException, IOException {
        String sql = """
                SELECT EVENT_NAME
                FROM information_schema.EVENTS
                WHERE EVENT_SCHEMA = ?
                ORDER BY EVENT_NAME
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, databaseName);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    String name = rs.getString(1);
                    String createSql = showCreate(connection, "EVENT", databaseName, name, 4);
                    writeDelimitedObject(writer, "EVENT", name, createSql);
                }
            }
        }
    }

    private void writeDelimitedObject(Writer writer, String objectType, String name, String createSql) throws IOException {
        writer.write("-- " + objectType + " structure for " + name + "\n");
        writer.write("DELIMITER $$\n");
        writer.write("DROP " + objectType + " IF EXISTS " + quoteIdentifier(name) + "$$\n");
        writer.write(createSql);
        writer.write("$$\n");
        writer.write("DELIMITER ;\n\n");
    }

    private List<String> listObjects(Connection connection, String databaseName, String tableType) throws SQLException {
        String sql = "SHOW FULL TABLES FROM " + quoteIdentifier(databaseName)
                + " WHERE Table_type = " + stringLiteral(tableType);
        List<String> names = new ArrayList<>();
        try (Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery(sql)) {
            while (rs.next()) {
                names.add(rs.getString(1));
            }
        }
        return names;
    }

    private String showCreate(Connection connection, String objectType, String databaseName, String objectName, int sqlColumn) throws SQLException {
        String sql = "SHOW CREATE " + objectType + " "
                + quoteIdentifier(databaseName) + "." + quoteIdentifier(objectName);
        try (Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery(sql)) {
            if (rs.next()) {
                return rs.getString(sqlColumn);
            }
        }
        throw new BizException("无法读取对象定义：" + objectName);
    }

    private String toSqlLiteral(Object value) throws SQLException, IOException {
        if (value == null) {
            return "NULL";
        }
        if (value instanceof byte[] bytes) {
            return bytesToHexLiteral(bytes);
        }
        if (value instanceof Blob blob) {
            return bytesToHexLiteral(blob.getBytes(1, Math.toIntExact(blob.length())));
        }
        if (value instanceof Clob clob) {
            return stringLiteral(clob.getSubString(1, Math.toIntExact(clob.length())));
        }
        if (value instanceof Number || value instanceof BigDecimal) {
            return value.toString();
        }
        if (value instanceof Boolean bool) {
            return bool ? "1" : "0";
        }
        if (value instanceof Date || value instanceof Time || value instanceof Timestamp
                || value instanceof LocalDate || value instanceof LocalTime || value instanceof LocalDateTime) {
            return stringLiteral(value.toString());
        }
        return stringLiteral(String.valueOf(value));
    }

    private String bytesToHexLiteral(byte[] bytes) {
        StringBuilder hex = new StringBuilder("X'");
        for (byte b : bytes) {
            hex.append(String.format("%02X", b));
        }
        hex.append("'");
        return hex.toString();
    }

    private String quoteIdentifier(String name) {
        if (name == null || name.isBlank()) {
            throw new BizException("SQL 标识符不能为空");
        }
        return "`" + name.replace("`", "``") + "`";
    }

    private String stringLiteral(String value) {
        if (value == null) {
            return "NULL";
        }
        return "'" + value
                .replace("\\", "\\\\")
                .replace("\u0000", "\\0")
                .replace("'", "''")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\u001A", "\\Z")
                + "'";
    }

    private String safeFilename(String value) {
        return value.replaceAll("[\\\\/:*?\"<>|]+", "_");
    }

    private record DatabaseInfo(String charset, String collation) {
    }
}
