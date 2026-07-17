package com.example.webmysql.db.dm;

import com.example.webmysql.common.BizException;
import com.example.webmysql.common.PageResult;
import com.example.webmysql.db.ConnectionContext;
import com.example.webmysql.db.DbFeature;
import com.example.webmysql.db.DbType;
import com.example.webmysql.db.adapter.DbAdapter;
import com.example.webmysql.db.dialect.DbDialect;
import com.example.webmysql.dto.table.CreateTableRequest;
import com.example.webmysql.dto.table.TableOperation;
import com.example.webmysql.dto.table.TableOperationType;
import com.example.webmysql.dto.table.UpdateTableRequest;
import com.example.webmysql.mapper.dm.DmDataMapper;
import com.example.webmysql.mapper.dm.DmDatabaseMapper;
import com.example.webmysql.mapper.dm.DmIndexMapper;
import com.example.webmysql.mapper.dm.DmTableMapper;
import com.example.webmysql.security.SqlIdentifierValidator;
import com.example.webmysql.vo.ColumnVO;
import com.example.webmysql.vo.DatabaseVO;
import com.example.webmysql.vo.IndexVO;
import com.example.webmysql.vo.TableVO;
import com.example.webmysql.vo.ViewVO;
import org.apache.ibatis.session.SqlSession;
import org.springframework.stereotype.Component;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class DmAdapter implements DbAdapter {
    private final DmDialect dialect;

    public DmAdapter(DmDialect dialect) {
        this.dialect = dialect;
    }

    @Override
    public DbType dbType() {
        return DbType.DM;
    }

    @Override
    public DbDialect dialect() {
        return dialect;
    }

    @Override
    public Set<DbFeature> supportedFeatures() {
        return Set.of(
                DbFeature.SCHEMA_LIST,
                DbFeature.TABLE_LIST,
                DbFeature.TABLE_CREATE,
                DbFeature.TABLE_DROP,
                DbFeature.TABLE_ALTER,
                DbFeature.ROW_QUERY,
                DbFeature.ROW_INSERT,
                DbFeature.ROW_UPDATE,
                DbFeature.ROW_DELETE,
                DbFeature.VIEW_MANAGE,
                DbFeature.INDEX_MANAGE,
                DbFeature.SQL_CONSOLE
        );
    }

    @Override
    public List<DatabaseVO> listDatabases(ConnectionContext context) {
        try (Connection conn = context.getDataSource().getConnection()) {
            DatabaseMetaData metadata = conn.getMetaData();
            List<DatabaseVO> schemas = new ArrayList<>();
            try (ResultSet rs = metadata.getSchemas()) {
                while (rs.next()) {
                    String schemaName = rs.getString("TABLE_SCHEM");
                    if (isUserSchema(schemaName)) {
                        DatabaseVO vo = new DatabaseVO();
                        vo.setName(schemaName);
                        schemas.add(vo);
                    }
                }
            }
            if (schemas.isEmpty() && isUserSchema(conn.getSchema())) {
                DatabaseVO vo = new DatabaseVO();
                vo.setName(conn.getSchema());
                schemas.add(vo);
            }
            schemas.sort(Comparator.comparing(DatabaseVO::getName));
            return schemas;
        } catch (SQLException ex) {
            throw new BizException("鏁版嵁搴撴煡璇㈠け璐ワ細" + ex.getMessage());
        }
    }

    @Override
    public int createDatabase(ConnectionContext context, String schemaName, String charset, String collation) {
        return withMapper(context, DmDatabaseMapper.class,
                mapper -> mapper.createDatabase(dialect.quotedSchemaName(schemaName)));
    }

    @Override
    public int updateDatabase(ConnectionContext context, String schemaName, String charset, String collation) {
        throw new BizException("达梦第一版暂不支持修改数据库属性");
    }

    @Override
    public int dropDatabase(ConnectionContext context, String schemaName) {
        return withMapper(context, DmDatabaseMapper.class,
                mapper -> mapper.dropDatabase(dialect.quotedSchemaName(schemaName)));
    }

    @Override
    public List<TableVO> listTables(ConnectionContext context, String schemaName) {
        return listTableLikeObjects(context, schemaName, "TABLE");
    }

    @Override
    public List<ColumnVO> listColumns(ConnectionContext context, String schemaName, String tableName) {
        String schema = schemaParam(schemaName);
        String table = objectParam(tableName);
        Set<String> primaryKeys = primaryKeyColumns(context, schema, table);
        List<ColumnVO> columns = new ArrayList<>();
        try (Connection conn = context.getDataSource().getConnection()) {
            DatabaseMetaData metadata = conn.getMetaData();
            try (ResultSet rs = metadata.getColumns(null, schema, table, "%")) {
                while (rs.next()) {
                    ColumnVO column = new ColumnVO();
                    String name = rs.getString("COLUMN_NAME");
                    String typeName = rs.getString("TYPE_NAME");
                    int nullable = rs.getInt("NULLABLE");
                    int columnSize = rs.getInt("COLUMN_SIZE");
                    int decimalDigits = rs.getInt("DECIMAL_DIGITS");
                    column.setName(name);
                    column.setDataType(typeName);
                    column.setColumnType(columnType(typeName, columnSize, decimalDigits));
                    column.setPrimaryKey(primaryKeys.contains(name));
                    column.setAutoIncrement("YES".equalsIgnoreCase(safeString(rs, "IS_AUTOINCREMENT")));
                    column.setNullable(nullable != DatabaseMetaData.columnNoNulls);
                    column.setDefaultValue(safeString(rs, "COLUMN_DEF"));
                    column.setComment(safeString(rs, "REMARKS"));
                    columns.add(column);
                }
            }
            return columns;
        } catch (SQLException ex) {
            throw new BizException("鏁版嵁搴撴煡璇㈠け璐ワ細" + ex.getMessage());
        }
    }

    @Override
    public String findTableComment(ConnectionContext context, String schemaName, String tableName) {
        List<TableVO> tables = listTableLikeObjects(context, schemaName, "TABLE");
        String table = objectParam(tableName);
        return tables.stream()
                .filter(item -> table.equalsIgnoreCase(item.getName()))
                .map(TableVO::getComment)
                .filter(comment -> comment != null && !comment.isBlank())
                .findFirst()
                .orElse(null);
    }

    @Override
    public Optional<String> findPrimaryKey(ConnectionContext context, String schemaName, String tableName) {
        return primaryKeyColumns(context, schemaParam(schemaName), objectParam(tableName)).stream().findFirst();
    }

    @Override
    public int createTable(ConnectionContext context, String schemaName, CreateTableRequest request) {
        int affected = withMapper(context, DmTableMapper.class, mapper -> mapper.createTable(
                dialect.quotedSchemaName(schemaName),
                dialect.fullTableName(schemaName, request.getTableName()),
                dialect.columnsDefinitionSql(request.getColumns())));
        applyTableAndColumnComments(context, schemaName, request.getTableName(), request.getComment(), request.getColumns());
        return affected;
    }

    @Override
    public int updateTable(ConnectionContext context, String schemaName, String tableName, UpdateTableRequest request) {
        if (request.getOperations() == null || request.getOperations().isEmpty()) {
            throw new BizException("至少需要包含一个修改操作");
        }

        int totalAffected = 0;
        String currentTableName = tableName;
        for (TableOperation op : request.getOperations()) {
            totalAffected += executeTableOperation(context, schemaName, currentTableName, op);
            if (op.getType() == TableOperationType.RENAME_TABLE && op.getColumn() != null) {
                currentTableName = op.getColumn().getName();
            }
        }
        return totalAffected;
    }

    private int executeTableOperation(ConnectionContext context, String schemaName,
                                      String currentTableName, TableOperation op) {
        String quotedSchema = dialect.quotedSchemaName(schemaName);
        return switch (op.getType()) {
            case ADD_COLUMN -> {
                int affected = withMapper(context, DmTableMapper.class,
                        mapper -> mapper.addColumn(quotedSchema,
                                dialect.fullTableName(schemaName, currentTableName),
                                dialect.columnsDefinitionSql(List.of(op.getColumn()))));
                applyColumnComment(context, schemaName, currentTableName, op.getColumn());
                yield affected;
            }
            case DROP_COLUMN -> {
                String columnName = requireColumnName(op, "删除字段");
                yield withMapper(context, DmTableMapper.class,
                        mapper -> mapper.dropColumn(quotedSchema,
                                dialect.fullTableName(schemaName, currentTableName),
                                dialect.quoteIdentifier(columnName)));
            }
            case MODIFY_COLUMN -> {
                int affected = withMapper(context, DmTableMapper.class,
                        mapper -> mapper.modifyColumn(quotedSchema,
                                dialect.fullTableName(schemaName, currentTableName),
                                dialect.columnsDefinitionSql(List.of(op.getColumn()))));
                applyColumnComment(context, schemaName, currentTableName, op.getColumn());
                yield affected;
            }
            case RENAME_TABLE -> {
                String newTableName = requireColumnName(op, "新表名");
                yield renameTable(context, schemaName, currentTableName, newTableName);
            }
            case SET_COMMENT -> {
                String comment = op.getColumn() == null ? null : op.getColumn().getComment();
                yield applyTableComment(context, schemaName, currentTableName, comment);
            }
        };
    }

    private int renameTable(ConnectionContext context, String schemaName, String oldTableName, String newTableName) {
        String sql = "ALTER TABLE " + dialect.fullTableName(schemaName, oldTableName)
                + " RENAME TO " + dialect.quoteIdentifier(newTableName);
        return jdbcUpdate(context, sql);
    }

    private void applyTableAndColumnComments(ConnectionContext context, String schemaName, String tableName,
                                             String tableComment, List<com.example.webmysql.dto.table.ColumnDefinition> columns) {
        if (tableComment != null && !tableComment.isBlank()) {
            applyTableComment(context, schemaName, tableName, tableComment);
        }
        if (columns == null) {
            return;
        }
        for (com.example.webmysql.dto.table.ColumnDefinition column : columns) {
            applyColumnComment(context, schemaName, tableName, column);
        }
    }

    private int applyTableComment(ConnectionContext context, String schemaName, String tableName, String comment) {
        String normalizedComment = comment == null ? "" : comment;
        return jdbcUpdate(context, "COMMENT ON TABLE " + dialect.fullTableName(schemaName, tableName)
                + " IS " + stringLiteral(normalizedComment));
    }

    private void applyColumnComment(ConnectionContext context, String schemaName, String tableName,
                                    com.example.webmysql.dto.table.ColumnDefinition column) {
        if (column == null || column.getComment() == null || column.getComment().isBlank()) {
            return;
        }
        jdbcUpdate(context, "COMMENT ON COLUMN " + dialect.fullTableName(schemaName, tableName)
                + "." + dialect.quoteIdentifier(column.getName()) + " IS " + stringLiteral(column.getComment()));
    }

    private String requireColumnName(TableOperation op, String fieldLabel) {
        if (op.getColumn() == null || op.getColumn().getName() == null || op.getColumn().getName().isBlank()) {
            throw new BizException(fieldLabel + "需要指定 column.name");
        }
        SqlIdentifierValidator.validate(op.getColumn().getName(), fieldLabel);
        return op.getColumn().getName();
    }

    @Override
    public int dropTable(ConnectionContext context, String schemaName, String tableName) {
        return withMapper(context, DmTableMapper.class,
                mapper -> mapper.dropTable(dialect.quotedSchemaName(schemaName), dialect.fullTableName(schemaName, tableName)));
    }

    @Override
    public PageResult<Map<String, Object>> pageRows(ConnectionContext context, String schemaName, String tableName, int page, int pageSize) {
        String fullName = dialect.fullTableName(schemaName, tableName);
        String quotedSchema = dialect.quotedSchemaName(schemaName);
        long total = withMapper(context, DmDataMapper.class, mapper -> mapper.countRows(quotedSchema, fullName));
        int offset = (page - 1) * pageSize;
        List<Map<String, Object>> records = withMapper(context, DmDataMapper.class,
                mapper -> mapper.pageRows(quotedSchema, fullName, pageSize, offset));
        return new PageResult<>(page, pageSize, total, records);
    }

    @Override
    public int insertRow(ConnectionContext context, String schemaName, String tableName, Map<String, Object> row) {
        return withMapper(context, DmDataMapper.class, mapper -> mapper.insertRow(
                dialect.quotedSchemaName(schemaName),
                dialect.fullTableName(schemaName, tableName),
                dialect.insertColumnsSql(row),
                dialect.insertValuesSql(row),
                row));
    }

    @Override
    public int updateRowByPk(ConnectionContext context, String schemaName, String tableName,
                             String primaryKey, Object primaryValue, Map<String, Object> row) {
        return withMapper(context, DmDataMapper.class, mapper -> mapper.updateRowByPk(
                dialect.quotedSchemaName(schemaName),
                dialect.fullTableName(schemaName, tableName),
                dialect.updateSetSql(row),
                dialect.quoteIdentifier(primaryKey),
                primaryValue,
                row));
    }

    @Override
    public int deleteRowByPk(ConnectionContext context, String schemaName, String tableName, String primaryKey, Object primaryValue) {
        return withMapper(context, DmDataMapper.class, mapper -> mapper.deleteRowByPk(
                dialect.quotedSchemaName(schemaName),
                dialect.fullTableName(schemaName, tableName),
                dialect.quoteIdentifier(primaryKey),
                primaryValue));
    }

    @Override
    public List<ViewVO> listViews(ConnectionContext context, String schemaName) {
        return listTableLikeObjects(context, schemaName, "VIEW").stream().map(table -> {
            ViewVO view = new ViewVO();
            view.setName(table.getName());
            view.setComment(table.getComment());
            return view;
        }).toList();
    }

    @Override
    public String createView(ConnectionContext context, String schemaName, String viewName, String viewDefinition, String comment) {
        String sql = "CREATE VIEW " + dialect.quoteIdentifier(schemaName) + "." + dialect.quoteIdentifier(viewName)
                + " AS " + viewDefinition;
        int affected = jdbcUpdate(context, sql);
        return "操作成功，影响 " + affected + " 行";
    }

    @Override
    public void dropView(ConnectionContext context, String schemaName, String viewName, boolean confirm) {
        if (!confirm) {
            throw new BizException("请确认后再执行该操作");
        }
        String sql = "DROP VIEW " + dialect.quoteIdentifier(schemaName) + "." + dialect.quoteIdentifier(viewName);
        jdbcUpdate(context, sql);
    }

    @Override
    public List<com.example.webmysql.vo.IndexVO> listIndexes(ConnectionContext context, String schemaName, String tableName) {
        String schema = schemaParam(schemaName);
        String table = objectParam(tableName);
        Set<String> primaryKeys = primaryKeyColumns(context, schema, table);
        List<IndexVO> indexes = new ArrayList<>();
        try (Connection conn = context.getDataSource().getConnection()) {
            DatabaseMetaData metadata = conn.getMetaData();
            try (ResultSet rs = metadata.getIndexInfo(null, schema, table, false, false)) {
                while (rs.next()) {
                    String indexName = rs.getString("INDEX_NAME");
                    String columnName = rs.getString("COLUMN_NAME");
                    if (indexName == null || columnName == null) {
                        continue;
                    }
                    IndexVO index = new IndexVO();
                    boolean nonUnique = rs.getBoolean("NON_UNIQUE");
                    index.setIndexName(indexName);
                    index.setColumnName(columnName);
                    index.setOrdinalPosition((int) rs.getShort("ORDINAL_POSITION"));
                    index.setUnique(!nonUnique);
                    index.setIndexType(primaryKeys.contains(columnName) ? "PRIMARY" : nonUnique ? "INDEX" : "UNIQUE");
                    indexes.add(index);
                }
            }
            indexes.sort(Comparator
                    .comparing(IndexVO::getIndexName, Comparator.nullsLast(String::compareToIgnoreCase))
                    .thenComparing(IndexVO::getOrdinalPosition, Comparator.nullsLast(Integer::compareTo)));
            return indexes;
        } catch (SQLException ex) {
            throw new BizException("鏁版嵁搴撴煡璇㈠け璐ワ細" + ex.getMessage());
        }
    }

    @Override
    public void createIndex(ConnectionContext context, String schemaName, String tableName,
                            String indexName, String indexType, List<String> columnNames, boolean unique) {
        String quotedColumns = columnNames.stream()
                .map(dialect::quoteIdentifier)
                .collect(Collectors.joining(", "));
        withMapper(context, DmIndexMapper.class, mapper -> mapper.createIndex(
                dialect.quotedSchemaName(schemaName),
                dialect.quoteIdentifier(indexName),
                dialect.fullTableName(schemaName, tableName),
                quotedColumns,
                unique));
    }

    @Override
    public void dropIndex(ConnectionContext context, String schemaName, String tableName, String indexName, boolean confirm) {
        if (!confirm) {
            throw new BizException("请确认后再执行该操作");
        }
        withMapper(context, DmIndexMapper.class, mapper -> mapper.dropIndex(
                dialect.quotedSchemaName(schemaName),
                tableName,
                dialect.quoteIdentifier(indexName)));
    }

    @Override
    public List<Map<String, Object>> listProcedures(ConnectionContext context, String schemaName) {
        return listProgrammableObjects(context, schemaName, "P");
    }

    @Override
    public List<Map<String, Object>> listFunctions(ConnectionContext context, String schemaName) {
        return listProgrammableObjects(context, schemaName, "FN", "IF", "TF");
    }

    @Override
    public void createFunction(ConnectionContext context, String schemaName, String functionName, String functionDefinition) {
        String sql = functionDefinition.trim()
                .replaceFirst("(?is)^CREATE\\s+FUNCTION\\s+", "CREATE OR REPLACE FUNCTION ")
                .replaceFirst("(?is)^CREATE\\s+OR\\s+REPLACE\\s+FUNCTION\\s+", "CREATE OR REPLACE FUNCTION ");
        if (!sql.toUpperCase(java.util.Locale.ROOT).startsWith("CREATE OR REPLACE FUNCTION ")) {
            throw new BizException("函数定义必须以 CREATE FUNCTION 或 CREATE OR REPLACE FUNCTION 开头");
        }
        jdbcUpdate(context, sql);
    }

    @Override
    public void dropFunction(ConnectionContext context, String schemaName, String functionName, boolean confirm) {
        if (!confirm) {
            throw new BizException("请确认后再执行该操作");
        }
        jdbcUpdate(context,
                "DROP FUNCTION " + dialect.quoteIdentifier(schemaName) + "." + dialect.quoteIdentifier(functionName));
    }

    @Override
    public List<Map<String, Object>> listTriggers(ConnectionContext context, String schemaName) {
        String sql = "SELECT t.TRIGGER_NAME AS name, t.TRIGGER_TYPE AS type, "
                + "s.TEXT AS definition "
                + "FROM INFORMATION_SCHEMA.TRIGGERS t "
                + "LEFT JOIN SYS.USER_SOURCE s ON s.NAME = t.TRIGGER_NAME AND s.TYPE = 'TRIGGER' "
                + "WHERE t.TRIGGER_SCHEMA = '" + schemaParam(schemaName) + "' "
                + "ORDER BY t.TRIGGER_NAME";
        return jdbcQuery(context, sql);
    }

    @Override
    public List<Map<String, Object>> listEvents(ConnectionContext context, String schemaName) {
        return List.of();
    }

    private List<Map<String, Object>> listProgrammableObjects(ConnectionContext context, String schemaName, String... types) {
        String inTypes = java.util.Arrays.stream(types)
                .map(type -> "'" + type + "'")
                .collect(Collectors.joining(", "));
        String sql = "SELECT o.OBJECT_NAME AS name, o.OBJECT_TYPE AS type, "
                + "s.TEXT AS definition "
                + "FROM SYS.USER_OBJECTS o "
                + "LEFT JOIN SYS.USER_SOURCE s ON s.NAME = o.OBJECT_NAME AND s.TYPE = o.OBJECT_TYPE "
                + "WHERE o.OWNER = '" + schemaParam(schemaName) + "' "
                + "AND o.OBJECT_TYPE IN (" + inTypes + ") "
                + "ORDER BY o.OBJECT_NAME";
        return jdbcQuery(context, sql);
    }

    private List<TableVO> listTableLikeObjects(ConnectionContext context, String schemaName, String objectType) {
        String schema = schemaParam(schemaName);
        List<TableVO> tables = new ArrayList<>();
        try (Connection conn = context.getDataSource().getConnection()) {
            DatabaseMetaData metadata = conn.getMetaData();
            List<String[]> typeCandidates = new ArrayList<>();
            if ("TABLE".equals(objectType)) {
                typeCandidates.add(new String[]{"TABLE"});
                typeCandidates.add(new String[]{"BASE TABLE"});
            } else {
                typeCandidates.add(new String[]{objectType});
            }
            for (String[] types : typeCandidates) {
                try (ResultSet rs = metadata.getTables(null, schema, "%", types)) {
                    while (rs.next()) {
                        TableVO vo = new TableVO();
                        vo.setName(rs.getString("TABLE_NAME"));
                        vo.setComment(safeString(rs, "REMARKS"));
                        tables.add(vo);
                    }
                }
                if (!tables.isEmpty()) {
                    break;
                }
            }
            tables.sort(Comparator.comparing(TableVO::getName, Comparator.nullsLast(String::compareToIgnoreCase)));
            return tables;
        } catch (SQLException ex) {
            throw new BizException("鏁版嵁搴撴煡璇㈠け璐ワ細" + ex.getMessage());
        }
    }

    private Set<String> primaryKeyColumns(ConnectionContext context, String schemaName, String tableName) {
        Set<String> columns = new HashSet<>();
        try (Connection conn = context.getDataSource().getConnection()) {
            DatabaseMetaData metadata = conn.getMetaData();
            try (ResultSet rs = metadata.getPrimaryKeys(null, schemaName, tableName)) {
                while (rs.next()) {
                    columns.add(rs.getString("COLUMN_NAME"));
                }
            }
            return columns;
        } catch (SQLException ex) {
            throw new BizException("鏁版嵁搴撴煡璇㈠け璐ワ細" + ex.getMessage());
        }
    }

    private boolean isUserSchema(String schemaName) {
        if (schemaName == null || schemaName.isBlank()) {
            return false;
        }
        String upper = schemaName.toUpperCase(java.util.Locale.ROOT);
        return !upper.startsWith("SYS")
                && !List.of("INFORMATION_SCHEMA", "CTISYS", "SYSAUDITOR", "SYSSSO", "SYSDBA").contains(upper);
    }

    private String columnType(String typeName, int columnSize, int decimalDigits) {
        if (typeName == null) {
            return "";
        }
        String upper = typeName.toUpperCase(java.util.Locale.ROOT);
        if (List.of("VARCHAR", "VARCHAR2", "CHAR", "NCHAR", "NVARCHAR2").contains(upper) && columnSize > 0) {
            return upper + "(" + columnSize + ")";
        }
        if (List.of("DECIMAL", "NUMERIC", "NUMBER").contains(upper) && columnSize > 0) {
            return upper + "(" + columnSize + "," + Math.max(decimalDigits, 0) + ")";
        }
        return upper;
    }

    private String safeString(ResultSet rs, String columnName) {
        try {
            return rs.getString(columnName);
        } catch (SQLException ex) {
            return null;
        }
    }

    private String schemaParam(String schemaName) {
        return dialect.normalizeIdentifier(schemaName);
    }

    private String objectParam(String objectName) {
        return dialect.normalizeIdentifier(objectName);
    }

    private List<Map<String, Object>> jdbcQuery(ConnectionContext context, String sql) {
        List<Map<String, Object>> results = new ArrayList<>();
        try (Connection conn = context.getDataSource().getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            java.sql.ResultSetMetaData metaData = rs.getMetaData();
            int columnCount = metaData.getColumnCount();
            while (rs.next()) {
                java.util.Map<String, Object> row = new java.util.LinkedHashMap<>();
                for (int i = 1; i <= columnCount; i++) {
                    row.put(metaData.getColumnLabel(i), rs.getObject(i));
                }
                results.add(row);
            }
        } catch (SQLException ex) {
            throw new BizException("数据库查询失败：" + ex.getMessage());
        }
        return results;
    }

    private int jdbcUpdate(ConnectionContext context, String sql) {
        try (Connection conn = context.getDataSource().getConnection();
             Statement stmt = conn.createStatement()) {
            return stmt.executeUpdate(sql);
        } catch (SQLException ex) {
            throw new BizException("数据库操作失败：" + ex.getMessage());
        }
    }

    private String stringLiteral(String value) {
        if (value == null) {
            return "NULL";
        }
        return "'" + value.replace("'", "''") + "'";
    }

    private <M, R> R withMapper(ConnectionContext context, Class<M> mapperType, Function<M, R> callback) {
        try (SqlSession session = context.getSqlSessionFactory().openSession(true)) {
            return callback.apply(session.getMapper(mapperType));
        }
    }
}
