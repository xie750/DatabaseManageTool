package com.example.webmysql.db.sqlserver;

import com.example.webmysql.common.BizException;
import com.example.webmysql.db.dialect.DbDialect;
import com.example.webmysql.dto.table.ColumnDefinition;
import com.example.webmysql.security.SqlIdentifierValidator;
import com.example.webmysql.security.SqlServerTypeValidator;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@Component
public class SqlServerDialect implements DbDialect {
    private static final String DEFAULT_SCHEMA = "dbo";

    @Override
    public String driverClassName() {
        return "com.microsoft.sqlserver.jdbc.SQLServerDriver";
    }

    @Override
    public String buildJdbcUrl(String host, int port) {
        return "jdbc:sqlserver://" + host + ":" + port
                + ";encrypt=false;trustServerCertificate=true";
    }

    @Override
    public String quoteIdentifier(String name) {
        SqlIdentifierValidator.validate(name, "SQL 标识符");
        if (name.contains("]")) {
            throw new BizException("SQL Server 标识符不能包含 ]");
        }
        return "[" + name + "]";
    }

    @Override
    public String fullTableName(String schemaName, String tableName) {
        return quoteIdentifier(schemaName) + "." + quoteIdentifier(DEFAULT_SCHEMA) + "." + quoteIdentifier(tableName);
    }

    public String quotedDatabaseName(String databaseName) {
        return quoteIdentifier(databaseName);
    }

    public String useDatabaseSql(String databaseName) {
        return "USE " + quotedDatabaseName(databaseName);
    }

    @Override
    public boolean isQuerySqlAllowed(String upperSql) {
        return upperSql.startsWith("SELECT") || upperSql.startsWith("WITH") || upperSql.startsWith("EXEC SP_HELP");
    }

    @Override
    public boolean allowSqlConsoleWrite() {
        return true;
    }

    @Override
    public String buildPagedSql(String originalSql, int page, int pageSize) {
        String trimmed = trimTrailingSemicolon(originalSql);
        String upper = trimmed.toUpperCase(Locale.ROOT);
        if (upper.contains(" OFFSET ") || upper.matches("(?s).*\\bTOP\\s+\\d+\\b.*")) {
            return trimmed;
        }
        int offset = (page - 1) * pageSize;
        if (!upper.contains(" ORDER BY ")) {
            trimmed += " ORDER BY (SELECT NULL)";
        }
        return trimmed + " OFFSET " + offset + " ROWS FETCH NEXT " + pageSize + " ROWS ONLY";
    }

    @Override
    public String columnsDefinitionSql(List<ColumnDefinition> columns) {
        if (columns == null || columns.isEmpty()) {
            throw new BizException("至少需要一个字段");
        }
        List<String> definitions = new ArrayList<>();
        List<String> primaryKeys = new ArrayList<>();
        for (ColumnDefinition column : columns) {
            SqlIdentifierValidator.validate(column.getName(), "字段名");
            SqlServerTypeValidator.validate(column);
            if (Boolean.TRUE.equals(column.getPrimaryKey())) {
                primaryKeys.add(quoteIdentifier(column.getName()));
            }
            definitions.add(columnSql(column));
        }
        if (!primaryKeys.isEmpty()) {
            definitions.add("PRIMARY KEY (" + String.join(", ", primaryKeys) + ")");
        }
        return String.join(",\n        ", definitions);
    }

    @Override
    public String insertColumnsSql(Map<String, Object> row) {
        return row.keySet().stream().map(this::quoteIdentifier).collect(Collectors.joining(", "));
    }

    @Override
    public String insertValuesSql(Map<String, Object> row) {
        return row.keySet().stream().map(key -> "#{row." + key + "}").collect(Collectors.joining(", "));
    }

    @Override
    public String updateSetSql(Map<String, Object> row) {
        return row.keySet().stream()
                .map(key -> quoteIdentifier(key) + " = #{row." + key + "}")
                .collect(Collectors.joining(", "));
    }

    private String columnSql(ColumnDefinition column) {
        List<String> parts = new ArrayList<>();
        String type = SqlServerTypeValidator.normalize(column.getDataType());
        parts.add(quoteIdentifier(column.getName()));
        parts.add(typeSql(type, column));
        if (Boolean.TRUE.equals(column.getAutoIncrement())) {
            if (!Boolean.TRUE.equals(column.getPrimaryKey())) {
                throw new BizException("SQL Server 自增字段必须是主键");
            }
            parts.add("IDENTITY(1,1)");
        }
        if (Boolean.FALSE.equals(column.getNullable()) || Boolean.TRUE.equals(column.getPrimaryKey())) {
            parts.add("NOT NULL");
        } else {
            parts.add("NULL");
        }
        String defaultValue = column.getDefaultValue();
        if (defaultValue != null && !defaultValue.isBlank()) {
            parts.add("DEFAULT " + defaultSql(type, defaultValue));
        }
        return String.join(" ", parts);
    }

    private String typeSql(String type, ColumnDefinition column) {
        return switch (type) {
            case "nvarchar", "varchar", "nchar", "char" ->
                    type.toUpperCase(Locale.ROOT) + "(" + column.getLength() + ")";
            case "decimal" -> {
                int precision = column.getPrecision() == null ? 18 : column.getPrecision();
                int scale = column.getScale() == null ? 0 : column.getScale();
                yield "DECIMAL(" + precision + ", " + scale + ")";
            }
            default -> type.toUpperCase(Locale.ROOT);
        };
    }

    private String defaultSql(String type, String value) {
        if (List.of("int", "bigint", "decimal", "float").contains(type)) {
            return value;
        }
        if ("bit".equals(type)) {
            if ("true".equalsIgnoreCase(value) || "1".equals(value)) {
                return "1";
            }
            if ("false".equalsIgnoreCase(value) || "0".equals(value)) {
                return "0";
            }
            throw new BizException("bit 默认值只能是 true、false、1 或 0");
        }
        if (List.of("datetime", "datetime2").contains(type) && "CURRENT_TIMESTAMP".equalsIgnoreCase(value)) {
            return "CURRENT_TIMESTAMP";
        }
        if ("uniqueidentifier".equals(type) && "NEWID()".equalsIgnoreCase(value)) {
            return "NEWID()";
        }
        return stringLiteral(value, type);
    }

    private String stringLiteral(String value, String type) {
        String escaped = value.replace("'", "''");
        if (type.startsWith("n") || "uniqueidentifier".equals(type)) {
            return "N'" + escaped + "'";
        }
        return "'" + escaped + "'";
    }
}
