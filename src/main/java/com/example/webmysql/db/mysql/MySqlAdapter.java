package com.example.webmysql.db.mysql;

import com.example.webmysql.common.BizException;
import com.example.webmysql.common.PageResult;
import com.example.webmysql.db.ConnectionContext;
import com.example.webmysql.db.DbFeature;
import com.example.webmysql.db.DbType;
import com.example.webmysql.db.adapter.DbAdapter;
import com.example.webmysql.db.dialect.DbDialect;
import com.example.webmysql.dto.table.ColumnDefinition;
import com.example.webmysql.dto.table.CreateTableRequest;
import com.example.webmysql.dto.table.TableOperation;
import com.example.webmysql.dto.table.TableOperationType;
import com.example.webmysql.dto.table.UpdateTableRequest;
import com.example.webmysql.mapper.DataMapper;
import com.example.webmysql.mapper.DatabaseMapper;
import com.example.webmysql.mapper.IndexMapper;
import com.example.webmysql.mapper.MetadataMapper;
import com.example.webmysql.mapper.TableMapper;
import com.example.webmysql.mapper.ViewMapper;
import com.example.webmysql.vo.ColumnVO;
import com.example.webmysql.vo.DatabaseVO;
import com.example.webmysql.vo.IndexVO;
import com.example.webmysql.vo.TableVO;
import com.example.webmysql.vo.ViewVO;
import com.example.webmysql.security.SqlIdentifierValidator;
import org.apache.ibatis.session.SqlSession;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class MySqlAdapter implements DbAdapter {
    private final MySqlDialect dialect;

    public MySqlAdapter(MySqlDialect dialect) {
        this.dialect = dialect;
    }

    @Override
    public DbType dbType() {
        return DbType.MYSQL;
    }

    @Override
    public DbDialect dialect() {
        return dialect;
    }

    @Override
    public Set<DbFeature> supportedFeatures() {
        return Set.of(
                DbFeature.SCHEMA_LIST,
                DbFeature.SCHEMA_CREATE,
                DbFeature.SCHEMA_DROP,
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
        return withMapper(context, DatabaseMapper.class, DatabaseMapper::listDatabases);
    }

    @Override
    public int createDatabase(ConnectionContext context, String schemaName, String charset, String collation) {
        return withMapper(context, DatabaseMapper.class,
                mapper -> mapper.createDatabase(dialect.quoteIdentifier(schemaName), charset, collation));
    }

    @Override
    public int updateDatabase(ConnectionContext context, String schemaName, String charset, String collation) {
        return withMapper(context, DatabaseMapper.class,
                mapper -> mapper.alterDatabase(dialect.quoteIdentifier(schemaName), charset, collation));
    }

    @Override
    public int dropDatabase(ConnectionContext context, String schemaName) {
        return withMapper(context, DatabaseMapper.class,
                mapper -> mapper.dropDatabase(dialect.quoteIdentifier(schemaName)));
    }

    @Override
    public List<TableVO> listTables(ConnectionContext context, String schemaName) {
        return withMapper(context, TableMapper.class, mapper -> mapper.listTables(schemaName));
    }

    @Override
    public List<ColumnVO> listColumns(ConnectionContext context, String schemaName, String tableName) {
        return withMapper(context, TableMapper.class, mapper -> mapper.listColumns(schemaName, tableName));
    }

    @Override
    public String findTableComment(ConnectionContext context, String schemaName, String tableName) {
        return withMapper(context, MetadataMapper.class, mapper -> mapper.findTableComment(schemaName, tableName));
    }

    @Override
    public Optional<String> findPrimaryKey(ConnectionContext context, String schemaName, String tableName) {
        return Optional.ofNullable(withMapper(context, MetadataMapper.class, mapper -> mapper.findPrimaryKey(schemaName, tableName)));
    }

    @Override
    public int createTable(ConnectionContext context, String schemaName, CreateTableRequest request) {
        return withMapper(context, TableMapper.class, mapper -> mapper.createTable(
                dialect.fullTableName(schemaName, request.getTableName()),
                dialect.columnsDefinitionSql(request.getColumns()),
                request.getComment()));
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
            // RENAME_TABLE 后，后续操作使用新表名
            if (op.getType() == TableOperationType.RENAME_TABLE && op.getColumn() != null) {
                currentTableName = op.getColumn().getName();
            }
        }
        return totalAffected;
    }

    private int executeTableOperation(ConnectionContext context, String schemaName,
                                       String currentTableName, TableOperation op) {
        return switch (op.getType()) {
            case ADD_COLUMN -> {
                validateColumnDefinition(op.getColumn(), "新增字段");
                String fullName = dialect.fullTableName(schemaName, currentTableName);
                String colSql = dialect.columnsDefinitionSql(java.util.List.of(op.getColumn()));
                yield withMapper(context, TableMapper.class,
                        mapper -> mapper.addColumn(fullName, colSql));
            }
            case DROP_COLUMN -> {
                String colName = requireColumnName(op, "删除字段");
                String fullName = dialect.fullTableName(schemaName, currentTableName);
                yield withMapper(context, TableMapper.class,
                        mapper -> mapper.dropColumn(fullName, dialect.quoteIdentifier(colName)));
            }
            case MODIFY_COLUMN -> {
                validateColumnDefinition(op.getColumn(), "修改字段");
                String fullName = dialect.fullTableName(schemaName, currentTableName);
                String colSql = dialect.columnsDefinitionSql(java.util.List.of(op.getColumn()));
                yield withMapper(context, TableMapper.class,
                        mapper -> mapper.modifyColumn(fullName, colSql));
            }
            case RENAME_TABLE -> {
                String newTableName = requireColumnName(op, "新表名");
                String oldFullName = dialect.fullTableName(schemaName, currentTableName);
                String newFullName = dialect.fullTableName(schemaName, newTableName);
                yield withMapper(context, TableMapper.class,
                        mapper -> mapper.renameTable(oldFullName, newFullName));
            }
            case SET_COMMENT -> {
                String comment = op.getColumn() != null ? op.getColumn().getComment() : null;
                if (comment == null || comment.isBlank()) {
                    throw new BizException("SET_COMMENT 操作需要提供 comment 字段");
                }
                String fullName = dialect.fullTableName(schemaName, currentTableName);
                yield withMapper(context, TableMapper.class,
                        mapper -> mapper.alterTableComment(fullName, comment));
            }
        };
    }

    private void validateColumnDefinition(ColumnDefinition column, String operation) {
        if (column == null || column.getName() == null || column.getName().isBlank()) {
            throw new BizException(operation + "操作需要指定字段名（column.name）");
        }
        if (column.getDataType() == null || column.getDataType().isBlank()) {
            throw new BizException(operation + "操作需要指定字段类型（column.dataType）");
        }
        SqlIdentifierValidator.validate(column.getName(), "字段名");
    }

    private String requireColumnName(TableOperation op, String fieldLabel) {
        if (op.getColumn() == null || op.getColumn().getName() == null || op.getColumn().getName().isBlank()) {
            throw new BizException(fieldLabel + "需要指定 column.name");
        }
        return op.getColumn().getName();
    }

    @Override
    public int dropTable(ConnectionContext context, String schemaName, String tableName) {
        return withMapper(context, TableMapper.class,
                mapper -> mapper.dropTable(dialect.fullTableName(schemaName, tableName)));
    }

    @Override
    public PageResult<Map<String, Object>> pageRows(ConnectionContext context, String schemaName, String tableName, int page, int pageSize) {
        String fullName = dialect.fullTableName(schemaName, tableName);
        long total = withMapper(context, DataMapper.class, mapper -> mapper.countRows(fullName));
        int offset = (page - 1) * pageSize;
        List<Map<String, Object>> records = withMapper(context, DataMapper.class, mapper -> mapper.pageRows(fullName, pageSize, offset));
        return new PageResult<>(page, pageSize, total, records);
    }

    @Override
    public int insertRow(ConnectionContext context, String schemaName, String tableName, Map<String, Object> row) {
        return withMapper(context, DataMapper.class, mapper -> mapper.insertRow(
                dialect.fullTableName(schemaName, tableName),
                dialect.insertColumnsSql(row),
                dialect.insertValuesSql(row),
                row));
    }

    @Override
    public int updateRowByPk(ConnectionContext context, String schemaName, String tableName, String primaryKey, Object primaryValue, Map<String, Object> row) {
        return withMapper(context, DataMapper.class, mapper -> mapper.updateRowByPk(
                dialect.fullTableName(schemaName, tableName),
                dialect.updateSetSql(row),
                dialect.quoteIdentifier(primaryKey),
                primaryValue,
                row));
    }

    @Override
    public int deleteRowByPk(ConnectionContext context, String schemaName, String tableName, String primaryKey, Object primaryValue) {
        return withMapper(context, DataMapper.class, mapper -> mapper.deleteRowByPk(
                dialect.fullTableName(schemaName, tableName),
                dialect.quoteIdentifier(primaryKey),
                primaryValue));
    }

    // ─── 视图管理 ────────────────────────────────

    @Override
    public List<ViewVO> listViews(ConnectionContext context, String schemaName) {
        return withMapper(context, ViewMapper.class, mapper -> mapper.listViews(schemaName));
    }

    @Override
    public String createView(ConnectionContext context, String schemaName, String viewName,
                             String viewDefinition, String comment) {
        String fullName = dialect.fullTableName(schemaName, viewName);
        String safeComment = (comment != null && !comment.isBlank())
                ? "/* " + comment.replace("*/", "* /") + " */"
                : null;
        int affected = withMapper(context, ViewMapper.class,
                mapper -> mapper.createView(fullName, viewDefinition, safeComment));
        return "操作成功，影响 " + affected + " 行";
    }

    @Override
    public void dropView(ConnectionContext context, String schemaName, String viewName, boolean confirm) {
        if (!confirm) {
            throw new BizException("请确认后再执行该操作");
        }
        String fullName = dialect.fullTableName(schemaName, viewName);
        withMapper(context, ViewMapper.class, mapper -> mapper.dropView(fullName));
    }

    // ─── 索引管理 ────────────────────────────────

    @Override
    public List<IndexVO> listIndexes(ConnectionContext context, String schemaName, String tableName) {
        String fullName = dialect.fullTableName(schemaName, tableName);
        List<IndexVO> indexes = withMapper(context, IndexMapper.class,
                mapper -> mapper.listIndexes(fullName));
        for (IndexVO index : indexes) {
            index.setIndexType(mapIndexType(index.getIndexName(), index.getUnique()));
        }
        return indexes;
    }

    @Override
    public void createIndex(ConnectionContext context, String schemaName, String tableName,
                            String indexName, String indexType, List<String> columnNames, boolean unique) {
        String fullTableName = dialect.fullTableName(schemaName, tableName);
        String quotedColumns = columnNames.stream()
                .map(dialect::quoteIdentifier)
                .collect(Collectors.joining(", "));
        String quotedIndexName = dialect.quoteIdentifier(indexName);
        withMapper(context, IndexMapper.class, mapper ->
                mapper.createIndex(quotedIndexName, fullTableName, quotedColumns, indexType, unique));
    }

    @Override
    public void dropIndex(ConnectionContext context, String schemaName, String tableName,
                          String indexName, boolean confirm) {
        if (!confirm) {
            throw new BizException("请确认后再执行该操作");
        }
        String fullTableName = dialect.fullTableName(schemaName, tableName);
        String quotedIndexName = dialect.quoteIdentifier(indexName);
        withMapper(context, IndexMapper.class, mapper -> mapper.dropIndex(quotedIndexName, fullTableName));
    }

    private String mapIndexType(String keyName, boolean unique) {
        if ("PRIMARY".equalsIgnoreCase(keyName)) {
            return "PRIMARY";
        }
        if (!unique) {
            return "UNIQUE";
        }
        return "INDEX";
    }

    // ─── 内部 JDBC 工具方法 ──────────────────────

    private <R> List<R> jdbcQuery(ConnectionContext context, String sql, RowMapper<R> mapper) {
        List<R> results = new ArrayList<>();
        try (Connection conn = context.getDataSource().getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                results.add(mapper.map(rs));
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

    // ─── 数据库对象浏览（只读展示） ──────────────

    @Override
    public List<java.util.Map<String, Object>> listProcedures(ConnectionContext context, String schemaName) {
        String sql = "SELECT ROUTINE_NAME AS name, ROUTINE_DEFINITION AS definition, "
                   + "ROUTINE_TYPE AS type "
                   + "FROM information_schema.ROUTINES "
                   + "WHERE ROUTINE_SCHEMA = '" + schemaName.replace("'", "''") + "' "
                   + "AND ROUTINE_TYPE = 'PROCEDURE'";
        return jdbcQuery(context, sql, rs -> {
            java.util.Map<String, Object> map = new java.util.HashMap<>();
            map.put("name", rs.getString("name"));
            map.put("definition", rs.getString("definition"));
            map.put("type", rs.getString("type"));
            return map;
        });
    }

    @Override
    public List<java.util.Map<String, Object>> listFunctions(ConnectionContext context, String schemaName) {
        String sql = "SELECT ROUTINE_NAME AS name, ROUTINE_DEFINITION AS definition, "
                   + "ROUTINE_TYPE AS type "
                   + "FROM information_schema.ROUTINES "
                   + "WHERE ROUTINE_SCHEMA = '" + schemaName.replace("'", "''") + "' "
                   + "AND ROUTINE_TYPE = 'FUNCTION'";
        return jdbcQuery(context, sql, rs -> {
            java.util.Map<String, Object> map = new java.util.HashMap<>();
            map.put("name", rs.getString("name"));
            map.put("definition", rs.getString("definition"));
            map.put("type", rs.getString("type"));
            return map;
        });
    }

    @Override
    public void createFunction(ConnectionContext context, String schemaName, String functionName, String functionDefinition) {
        String sql = normalizeCreateFunctionSql(functionDefinition);
        String upperSql = sql.toUpperCase(java.util.Locale.ROOT);
        if (!upperSql.startsWith("CREATE FUNCTION ")) {
            throw new BizException("函数定义必须以 CREATE FUNCTION 开头");
        }
        jdbcUpdate(context, "DROP FUNCTION IF EXISTS " + dialect.fullTableName(schemaName, functionName));
        jdbcUpdate(context, sql);
    }

    private String normalizeCreateFunctionSql(String functionDefinition) {
        String sql = functionDefinition.trim()
                .replaceAll("(?im)^\\s*DELIMITER\\s+\\S+\\s*$", "")
                .trim()
                .replaceFirst("(?is)^CREATE\\s+OR\\s+REPLACE\\s+FUNCTION\\s+", "CREATE FUNCTION ")
                .trim();
        sql = sql.replaceAll("(?s)\\s*(\\$\\$|//)\\s*$", "").trim();
        if (sql.endsWith(";")) {
            sql = sql.substring(0, sql.length() - 1).trim();
        }
        return sql;
    }

    @Override
    public void dropFunction(ConnectionContext context, String schemaName, String functionName, boolean confirm) {
        if (!confirm) {
            throw new BizException("请确认后再执行该操作");
        }
        jdbcUpdate(context, "DROP FUNCTION " + dialect.fullTableName(schemaName, functionName));
    }

    @Override
    public List<java.util.Map<String, Object>> listTriggers(ConnectionContext context, String schemaName) {
        String sql = "SELECT TRIGGER_NAME AS name, ACTION_STATEMENT AS definition, "
                   + "EVENT_MANIPULATION AS event, ACTION_TIMING AS timing, "
                   + "EVENT_OBJECT_TABLE AS tableName "
                   + "FROM information_schema.TRIGGERS "
                   + "WHERE TRIGGER_SCHEMA = '" + schemaName.replace("'", "''") + "'";
        return jdbcQuery(context, sql, rs -> {
            java.util.Map<String, Object> map = new java.util.HashMap<>();
            map.put("name", rs.getString("name"));
            map.put("definition", rs.getString("definition"));
            map.put("event", rs.getString("event"));
            map.put("timing", rs.getString("timing"));
            map.put("tableName", rs.getString("tableName"));
            return map;
        });
    }

    @Override
    public List<java.util.Map<String, Object>> listEvents(ConnectionContext context, String schemaName) {
        String sql = "SELECT EVENT_NAME AS name, EVENT_DEFINITION AS definition, "
                   + "EVENT_TYPE, EXECUTE_AT, INTERVAL_VALUE, INTERVAL_FIELD "
                   + "FROM information_schema.EVENTS "
                   + "WHERE EVENT_SCHEMA = '" + schemaName.replace("'", "''") + "'";
        return jdbcQuery(context, sql, rs -> {
            java.util.Map<String, Object> map = new java.util.HashMap<>();
            map.put("name", rs.getString("name"));
            map.put("definition", rs.getString("definition"));
            map.put("eventType", rs.getString("EVENT_TYPE"));
            map.put("executeAt", rs.getString("EXECUTE_AT"));
            map.put("intervalValue", rs.getString("INTERVAL_VALUE"));
            map.put("intervalField", rs.getString("INTERVAL_FIELD"));
            return map;
        });
    }

    @FunctionalInterface
    private interface RowMapper<R> {
        R map(ResultSet rs) throws SQLException;
    }

    // ─── MyBatis Mapper 工具 ────────────────────

    private <M, R> R withMapper(ConnectionContext context, Class<M> mapperType, Function<M, R> callback) {
        try (SqlSession session = context.getSqlSessionFactory().openSession(true)) {
            return callback.apply(session.getMapper(mapperType));
        }
    }
}
