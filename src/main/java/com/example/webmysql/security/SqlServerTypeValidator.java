package com.example.webmysql.security;

import com.example.webmysql.common.BizException;
import com.example.webmysql.dto.table.ColumnDefinition;

import java.util.Locale;
import java.util.Set;

public final class SqlServerTypeValidator {
    private static final Set<String> SUPPORTED_TYPES = Set.of(
            "int",
            "bigint",
            "decimal",
            "float",
            "nvarchar",
            "varchar",
            "nchar",
            "char",
            "text",
            "ntext",
            "date",
            "datetime",
            "datetime2",
            "time",
            "bit",
            "uniqueidentifier"
    );

    private SqlServerTypeValidator() {
    }

    public static void validate(ColumnDefinition column) {
        if (column == null || column.getDataType() == null || column.getDataType().isBlank()) {
            throw new BizException("字段类型不能为空");
        }
        String type = normalize(column.getDataType());
        if (!SUPPORTED_TYPES.contains(type)) {
            throw new BizException("SQL Server 暂不支持字段类型：" + column.getDataType());
        }
        if (Set.of("nvarchar", "varchar", "nchar", "char").contains(type)) {
            Integer length = column.getLength();
            if (length == null || length < 1 || length > 4000) {
                throw new BizException(type + " 长度必须在 1 到 4000 之间");
            }
        }
        if ("decimal".equals(type)) {
            Integer precision = column.getPrecision();
            Integer scale = column.getScale();
            if (precision != null && (precision < 1 || precision > 38)) {
                throw new BizException("decimal 精度必须在 1 到 38 之间");
            }
            if (scale != null && scale < 0) {
                throw new BizException("decimal 小数位不能小于 0");
            }
            if (precision != null && scale != null && scale > precision) {
                throw new BizException("decimal 小数位不能大于精度");
            }
        }
        if (Boolean.TRUE.equals(column.getAutoIncrement())
                && !Set.of("int", "bigint").contains(type)) {
            throw new BizException("SQL Server 自增字段必须是 int 或 bigint");
        }
    }

    public static String normalize(String dataType) {
        return dataType.trim().toLowerCase(Locale.ROOT);
    }
}
