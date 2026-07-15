package com.example.webmysql.security;

import com.example.webmysql.common.BizException;
import com.example.webmysql.dto.table.ColumnDefinition;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Set;

public final class MysqlTypeValidator {
    private static final Set<String> TYPES = Set.of(
            "int", "bigint", "decimal", "double", "varchar", "char",
            "text", "longtext", "date", "datetime", "timestamp", "time", "boolean"
    );

    private MysqlTypeValidator() {
    }

    public static String normalize(String dataType) {
        if (dataType == null) {
            throw new BizException("字段类型不能为空");
        }
        String type = dataType.toLowerCase(Locale.ROOT).trim();
        if (!TYPES.contains(type)) {
            throw new BizException("字段类型不支持：" + dataType);
        }
        return type;
    }

    public static void validate(ColumnDefinition column) {
        String type = normalize(column.getDataType());
        if ("varchar".equals(type) || "char".equals(type)) {
            int length = column.getLength() == null ? 0 : column.getLength();
            if (length < 1 || length > 65535) {
                throw new BizException(column.getName() + " 的长度必须在 1 到 65535 之间");
            }
        }
        if ("decimal".equals(type)) {
            int precision = column.getPrecision() == null ? 10 : column.getPrecision();
            int scale = column.getScale() == null ? 0 : column.getScale();
            if (precision < 1 || precision > 65 || scale < 0 || scale > 30 || scale > precision) {
                throw new BizException(column.getName() + " 的 decimal 精度不合法");
            }
        }
        validateDefaultValue(type, column.getDefaultValue(), column.getName());
    }

    private static void validateDefaultValue(String type, String defaultValue, String columnName) {
        if (defaultValue == null || defaultValue.isBlank()) {
            return;
        }
        if ("text".equals(type) || "longtext".equals(type)) {
            throw new BizException(columnName + " 的文本类型不支持默认值");
        }
        if (Set.of("int", "bigint", "decimal", "double").contains(type)) {
            try {
                new BigDecimal(defaultValue);
            } catch (NumberFormatException ex) {
                throw new BizException(columnName + " 的默认值必须是数字");
            }
        }
        if (Set.of("datetime", "timestamp").contains(type)
                && !"CURRENT_TIMESTAMP".equalsIgnoreCase(defaultValue)
                && !defaultValue.matches("^\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}$")) {
            throw new BizException(columnName + " 的时间默认值不合法");
        }
    }
}
