package com.example.webmysql.db.dialect;

import com.example.webmysql.dto.table.ColumnDefinition;

import java.util.List;
import java.util.Map;

public interface DbDialect {

    // ─── 连接信息 ──────────────────────────────
    String driverClassName();

    String buildJdbcUrl(String host, int port);

    // ─── 标识符处理 ────────────────────────────

    String quoteIdentifier(String name);

    String fullTableName(String schemaName, String tableName);

    String columnsDefinitionSql(List<ColumnDefinition> columns);

    String insertColumnsSql(Map<String, Object> row);

    String insertValuesSql(Map<String, Object> row);

    String updateSetSql(Map<String, Object> row);
}
