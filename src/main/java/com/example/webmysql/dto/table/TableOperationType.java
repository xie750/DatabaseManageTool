package com.example.webmysql.dto.table;

/**
 * 表结构修改操作类型。
 * 每个操作对应 MySQL 的一条 ALTER TABLE 子句。
 */
public enum TableOperationType {

    /**
     * 新增字段。
     * payload 使用 ColumnDefinition，其中 name / dataType 必填，
     * length / precision / scale / primaryKey / autoIncrement / nullable / defaultValue / comment 可选。
     */
    ADD_COLUMN,

    /**
     * 删除字段。
     * payload 使用 ColumnDefinition，其中 name 必填（指定要删除的字段名），
     * 其他字段忽略。
     */
    DROP_COLUMN,

    /**
     * 修改字段。
     * payload 使用 ColumnDefinition，其中 name（现有字段名）/ dataType 必填，
     * 其他字段按需要传入（只修改传入的字段）。
     */
    MODIFY_COLUMN,

    /**
     * 重命名表。
     * payload 使用 ColumnDefinition，其中 name 必填（新表名），
     * 其他字段忽略。
     */
    RENAME_TABLE,

    /**
     * 修改表备注。
     * payload 使用 ColumnDefinition，其中 comment 必填，
     * 其他字段忽略。
     */
    SET_COMMENT
}
