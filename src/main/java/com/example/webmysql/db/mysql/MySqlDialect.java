package com.example.webmysql.db.mysql;

import com.example.webmysql.common.BizException;
import com.example.webmysql.db.dialect.DbDialect;
import com.example.webmysql.dto.table.ColumnDefinition;
import com.example.webmysql.security.MysqlTypeValidator;
import com.example.webmysql.security.SqlIdentifierValidator;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@Component
public class MySqlDialect implements DbDialect {

    // ─── 连接信息 ──────────────────────────────

    @Override
    public String driverClassName() {
        return "com.mysql.cj.jdbc.Driver";
    }

    @Override
    public String buildJdbcUrl(String host, int port) {
        return "jdbc:mysql://" + host + ":" + port
                + "/?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai"
                + "&useSSL=false&allowPublicKeyRetrieval=true";
    }

    @Override
    public String quoteIdentifier(String name) {
        SqlIdentifierValidator.validate(name, "SQL 标识符");
        return "`" + name + "`";
    }

    @Override
    public String fullTableName(String schemaName, String tableName) {
        return quoteIdentifier(schemaName) + "." + quoteIdentifier(tableName);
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
            MysqlTypeValidator.validate(column);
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
        String type = MysqlTypeValidator.normalize(column.getDataType());
        parts.add(quoteIdentifier(column.getName()));
        parts.add(typeSql(type, column));
        if (Boolean.FALSE.equals(column.getNullable()) || Boolean.TRUE.equals(column.getPrimaryKey())) {
            parts.add("NOT NULL");
        } else {
            parts.add("NULL");
        }
        if (Boolean.TRUE.equals(column.getAutoIncrement())) {
            if (!Boolean.TRUE.equals(column.getPrimaryKey()) || !List.of("int", "bigint").contains(type)) {
                throw new BizException("自增字段必须是 int 或 bigint 主键");
            }
            parts.add("AUTO_INCREMENT");
        }
        String defaultValue = column.getDefaultValue();
        if (defaultValue != null && !defaultValue.isBlank()) {
            parts.add("DEFAULT " + defaultSql(type, defaultValue));
        }
        if (column.getComment() != null && !column.getComment().isBlank()) {
            parts.add("COMMENT " + stringLiteral(column.getComment()));
        }
        return String.join(" ", parts);
    }

    private String typeSql(String type, ColumnDefinition column) {
        return switch (type) {
            case "varchar", "char" -> type.toUpperCase(Locale.ROOT) + "(" + column.getLength() + ")";
            case "decimal" -> {
                int precision = column.getPrecision() == null ? 10 : column.getPrecision();
                int scale = column.getScale() == null ? 0 : column.getScale();
                yield "DECIMAL(" + precision + ", " + scale + ")";
            }
            case "boolean" -> "BOOLEAN";
            default -> type.toUpperCase(Locale.ROOT);
        };
    }

    private String defaultSql(String type, String value) {
        if (List.of("int", "bigint", "decimal", "double").contains(type)) {
            return value;
        }
        if ("boolean".equals(type)) {
            if ("true".equalsIgnoreCase(value) || "1".equals(value)) {
                return "1";
            }
            if ("false".equalsIgnoreCase(value) || "0".equals(value)) {
                return "0";
            }
            throw new BizException("boolean 默认值只能是 true、false、1 或 0");
        }
        if (List.of("datetime", "timestamp").contains(type) && "CURRENT_TIMESTAMP".equalsIgnoreCase(value)) {
            return "CURRENT_TIMESTAMP";
        }
        return stringLiteral(value);
    }

    private String stringLiteral(String value) {
        return "'" + value.replace("\\", "\\\\").replace("'", "''") + "'";
    }
}
