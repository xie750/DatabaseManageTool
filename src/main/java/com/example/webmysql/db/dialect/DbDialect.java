package com.example.webmysql.db.dialect;

import com.example.webmysql.dto.table.ColumnDefinition;

import java.util.List;
import java.util.Locale;
import java.util.Map;

public interface DbDialect {

    // ─── 连接信息 ──────────────────────────────
    String driverClassName();

    String buildJdbcUrl(String host, int port);

    default String useDatabaseSql(String databaseName) {
        return "USE " + quoteIdentifier(databaseName);
    }

    // ─── 标识符处理 ────────────────────────────

    String quoteIdentifier(String name);

    String fullTableName(String schemaName, String tableName);

    String columnsDefinitionSql(List<ColumnDefinition> columns);

    String insertColumnsSql(Map<String, Object> row);

    String insertValuesSql(Map<String, Object> row);

    String updateSetSql(Map<String, Object> row);

    default boolean isQuerySqlAllowed(String upperSql) {
        return upperSql.startsWith("SELECT")
                || upperSql.startsWith("SHOW")
                || upperSql.startsWith("DESCRIBE")
                || upperSql.startsWith("DESC")
                || upperSql.startsWith("EXPLAIN");
    }

    default boolean allowSqlConsoleWrite() {
        return false;
    }

    default String buildPagedSql(String originalSql, int page, int pageSize) {
        String trimmed = trimTrailingSemicolon(originalSql);
        int limitIndex = findLimitKeywordIndex(trimmed);
        if (limitIndex >= 0) {
            trimmed = trimmed.substring(0, limitIndex).trim();
        }
        int offset = (page - 1) * pageSize;
        return trimmed + " LIMIT " + pageSize + " OFFSET " + offset;
    }

    private int findLimitKeywordIndex(String sql) {
        String upper = sql.toUpperCase(Locale.ROOT);
        int limitPos = upper.lastIndexOf(" LIMIT ");
        if (limitPos < 0) {
            return -1;
        }
        int afterLimit = limitPos + 6;
        while (afterLimit < upper.length() && Character.isWhitespace(upper.charAt(afterLimit))) {
            afterLimit++;
        }
        if (afterLimit < upper.length() && Character.isDigit(upper.charAt(afterLimit))) {
            return limitPos;
        }
        return -1;
    }

    default String trimTrailingSemicolon(String sql) {
        String trimmed = sql.trim();
        if (trimmed.endsWith(";")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1).trim();
        }
        return trimmed;
    }
}
