package com.example.webmysql.dto.table;

/**
 * 单条表结构修改操作。
 *
 * <p>JSON 示例：</p>
 * <pre>
 * // 新增字段
 * { "type": "ADD_COLUMN", "column": { "name": "age", "dataType": "int", "nullable": true } }
 *
 * // 删除字段
 * { "type": "DROP_COLUMN", "column": { "name": "old_col" } }
 *
 * // 修改字段
 * { "type": "MODIFY_COLUMN", "column": { "name": "username", "dataType": "varchar", "length": 100 } }
 *
 * // 重命名表
 * { "type": "RENAME_TABLE", "column": { "name": "new_user" } }
 *
 * // 修改表备注
 * { "type": "SET_COMMENT", "column": { "comment": "新备注" } }
 * </pre>
 */
public class TableOperation {

    /**
     * 操作类型。
     */
    private TableOperationType type;

    /**
     * 操作参数。
     * <p>不同 type 使用的字段不同：</p>
     * <ul>
     *   <li>ADD_COLUMN:    column.name（字段名，必填）, column.dataType（必填）, column.length, column.precision, column.scale, column.primaryKey, column.autoIncrement, column.nullable, column.defaultValue, column.comment</li>
     *   <li>DROP_COLUMN:   column.name（要删除的字段名，必填）</li>
     *   <li>MODIFY_COLUMN: column.name（现有字段名，必填）, column.dataType（必填）, column.length, column.precision, column.scale, column.nullable, column.defaultValue, column.comment</li>
     *   <li>RENAME_TABLE:  column.name（新表名，必填）</li>
     *   <li>SET_COMMENT:   column.comment（新备注，必填）</li>
     * </ul>
     */
    private ColumnDefinition column;

    public TableOperationType getType() {
        return type;
    }

    public void setType(TableOperationType type) {
        this.type = type;
    }

    public ColumnDefinition getColumn() {
        return column;
    }

    public void setColumn(ColumnDefinition column) {
        this.column = column;
    }
}
