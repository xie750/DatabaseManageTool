package com.example.webmysql.db.sqlserver;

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
import com.example.webmysql.mapper.sqlserver.SqlServerDataMapper;
import com.example.webmysql.mapper.sqlserver.SqlServerDatabaseMapper;
import com.example.webmysql.mapper.sqlserver.SqlServerIndexMapper;
import com.example.webmysql.mapper.sqlserver.SqlServerTableMapper;
import com.example.webmysql.mapper.sqlserver.SqlServerViewMapper;
import com.example.webmysql.security.SqlIdentifierValidator;
import com.example.webmysql.vo.ColumnVO;
import com.example.webmysql.vo.DatabaseVO;
import com.example.webmysql.vo.IndexVO;
import com.example.webmysql.vo.TableVO;
import com.example.webmysql.vo.ViewVO;
import org.apache.ibatis.session.SqlSession;
import org.springframework.stereotype.Component;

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
public class SqlServerAdapter implements DbAdapter {
    private final SqlServerDialect dialect;

    public SqlServerAdapter(SqlServerDialect dialect) {
        this.dialect = dialect;
    }

    @Override
    public DbType dbType() {
        return DbType.SQL_SERVER;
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
        return withMapper(context, SqlServerDatabaseMapper.class, SqlServerDatabaseMapper::listDatabases);
    }

    @Override
    public int createDatabase(ConnectionContext context, String schemaName, String charset, String collation) {
        return withMapper(context, SqlServerDatabaseMapper.class,
                mapper -> mapper.createDatabase(dialect.quotedDatabaseName(schemaName)));
    }

    @Override
    public int updateDatabase(ConnectionContext context, String schemaName, String charset, String collation) {
        throw new BizException("SQL Server 第一版暂不支持修改数据库属性");
    }

    @Override
    public int dropDatabase(ConnectionContext context, String schemaName) {
        return withMapper(context, SqlServerDatabaseMapper.class,
                mapper -> mapper.dropDatabase(dialect.quotedDatabaseName(schemaName)));
    }

    @Override
    public List<TableVO> listTables(ConnectionContext context, String schemaName) {
        return withMapper(context, SqlServerTableMapper.class,
                mapper -> mapper.listTables(dialect.quotedDatabaseName(schemaName)));
    }

    @Override
    public List<ColumnVO> listColumns(ConnectionContext context, String schemaName, String tableName) {
        return withMapper(context, SqlServerTableMapper.class,
                mapper -> mapper.listColumns(dialect.quotedDatabaseName(schemaName), tableName));
    }

    @Override
    public String findTableComment(ConnectionContext context, String schemaName, String tableName) {
        return withMapper(context, SqlServerTableMapper.class,
                mapper -> mapper.findTableComment(dialect.quotedDatabaseName(schemaName), tableName));
    }

    @Override
    public Optional<String> findPrimaryKey(ConnectionContext context, String schemaName, String tableName) {
        return Optional.ofNullable(withMapper(context, SqlServerTableMapper.class,
                mapper -> mapper.findPrimaryKey(dialect.quotedDatabaseName(schemaName), tableName)));
    }

    @Override
    public int createTable(ConnectionContext context, String schemaName, CreateTableRequest request) {
        return withMapper(context, SqlServerTableMapper.class, mapper -> mapper.createTable(
                dialect.quotedDatabaseName(schemaName),
                dialect.fullTableName(schemaName, request.getTableName()),
                dialect.columnsDefinitionSql(request.getColumns())));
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
        String databaseName = dialect.quotedDatabaseName(schemaName);
        return switch (op.getType()) {
            case ADD_COLUMN -> withMapper(context, SqlServerTableMapper.class,
                    mapper -> mapper.addColumn(databaseName,
                            dialect.fullTableName(schemaName, currentTableName),
                            dialect.columnsDefinitionSql(List.of(op.getColumn()))));
            case DROP_COLUMN -> {
                String columnName = requireColumnName(op, "删除字段");
                yield withMapper(context, SqlServerTableMapper.class,
                        mapper -> mapper.dropColumn(databaseName,
                                dialect.fullTableName(schemaName, currentTableName),
                                dialect.quoteIdentifier(columnName)));
            }
            case MODIFY_COLUMN -> withMapper(context, SqlServerTableMapper.class,
                    mapper -> mapper.modifyColumn(databaseName,
                            dialect.fullTableName(schemaName, currentTableName),
                            dialect.columnsDefinitionSql(List.of(op.getColumn()))));
            case RENAME_TABLE -> {
                String newTableName = requireColumnName(op, "新表名");
                yield renameTable(context, schemaName, currentTableName, newTableName);
            }
            case SET_COMMENT -> throw new BizException("SQL Server 第一版暂不支持编辑表注释");
        };
    }

    private int renameTable(ConnectionContext context, String databaseName, String oldTableName, String newTableName) {
        String sql = "EXEC sp_rename N'dbo." + oldTableName.replace("'", "''")
                + "', N'" + newTableName.replace("'", "''") + "'";
        return jdbcUpdateInDatabase(context, databaseName, sql);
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
        return withMapper(context, SqlServerTableMapper.class,
                mapper -> mapper.dropTable(dialect.quotedDatabaseName(schemaName), dialect.fullTableName(schemaName, tableName)));
    }

    @Override
    public PageResult<Map<String, Object>> pageRows(ConnectionContext context, String schemaName, String tableName, int page, int pageSize) {
        String fullName = dialect.fullTableName(schemaName, tableName);
        String databaseName = dialect.quotedDatabaseName(schemaName);
        long total = withMapper(context, SqlServerDataMapper.class, mapper -> mapper.countRows(databaseName, fullName));
        int offset = (page - 1) * pageSize;
        List<Map<String, Object>> records = withMapper(context, SqlServerDataMapper.class,
                mapper -> mapper.pageRows(databaseName, fullName, pageSize, offset));
        return new PageResult<>(page, pageSize, total, records);
    }

    @Override
    public int insertRow(ConnectionContext context, String schemaName, String tableName, Map<String, Object> row) {
        return withMapper(context, SqlServerDataMapper.class, mapper -> mapper.insertRow(
                dialect.quotedDatabaseName(schemaName),
                dialect.fullTableName(schemaName, tableName),
                dialect.insertColumnsSql(row),
                dialect.insertValuesSql(row),
                row));
    }

    @Override
    public int updateRowByPk(ConnectionContext context, String schemaName, String tableName,
                             String primaryKey, Object primaryValue, Map<String, Object> row) {
        return withMapper(context, SqlServerDataMapper.class, mapper -> mapper.updateRowByPk(
                dialect.quotedDatabaseName(schemaName),
                dialect.fullTableName(schemaName, tableName),
                dialect.updateSetSql(row),
                dialect.quoteIdentifier(primaryKey),
                primaryValue,
                row));
    }

    @Override
    public int deleteRowByPk(ConnectionContext context, String schemaName, String tableName, String primaryKey, Object primaryValue) {
        return withMapper(context, SqlServerDataMapper.class, mapper -> mapper.deleteRowByPk(
                dialect.quotedDatabaseName(schemaName),
                dialect.fullTableName(schemaName, tableName),
                dialect.quoteIdentifier(primaryKey),
                primaryValue));
    }

    @Override
    public List<ViewVO> listViews(ConnectionContext context, String schemaName) {
        return withMapper(context, SqlServerViewMapper.class,
                mapper -> mapper.listViews(dialect.quotedDatabaseName(schemaName)));
    }

    @Override
    public String createView(ConnectionContext context, String schemaName, String viewName, String viewDefinition, String comment) {
        String sql = "CREATE VIEW " + dialect.quoteIdentifier("dbo") + "." + dialect.quoteIdentifier(viewName)
                + " AS " + viewDefinition;
        int affected = jdbcUpdateInDatabase(context, schemaName, sql);
        return "操作成功，影响 " + affected + " 行";
    }

    @Override
    public void dropView(ConnectionContext context, String schemaName, String viewName, boolean confirm) {
        if (!confirm) {
            throw new BizException("请确认后再执行该操作");
        }
        String sql = "DROP VIEW " + dialect.quoteIdentifier("dbo") + "." + dialect.quoteIdentifier(viewName);
        jdbcUpdateInDatabase(context, schemaName, sql);
    }

    @Override
    public List<IndexVO> listIndexes(ConnectionContext context, String schemaName, String tableName) {
        return withMapper(context, SqlServerIndexMapper.class,
                mapper -> mapper.listIndexes(dialect.quotedDatabaseName(schemaName), tableName));
    }

    @Override
    public void createIndex(ConnectionContext context, String schemaName, String tableName,
                            String indexName, String indexType, List<String> columnNames, boolean unique) {
        String quotedColumns = columnNames.stream()
                .map(dialect::quoteIdentifier)
                .collect(Collectors.joining(", "));
        withMapper(context, SqlServerIndexMapper.class, mapper -> mapper.createIndex(
                dialect.quotedDatabaseName(schemaName),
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
        withMapper(context, SqlServerIndexMapper.class, mapper -> mapper.dropIndex(
                dialect.quotedDatabaseName(schemaName),
                dialect.quoteIdentifier(indexName),
                dialect.fullTableName(schemaName, tableName)));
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
                .replaceFirst("(?is)^CREATE\\s+FUNCTION\\s+", "CREATE OR ALTER FUNCTION ")
                .replaceFirst("(?is)^CREATE\\s+OR\\s+REPLACE\\s+FUNCTION\\s+", "CREATE OR ALTER FUNCTION ");
        if (!sql.toUpperCase(java.util.Locale.ROOT).startsWith("CREATE OR ALTER FUNCTION ")) {
            throw new BizException("函数定义必须以 CREATE FUNCTION 或 CREATE OR ALTER FUNCTION 开头");
        }
        jdbcUpdateInDatabase(context, schemaName, sql);
    }

    @Override
    public void dropFunction(ConnectionContext context, String schemaName, String functionName, boolean confirm) {
        if (!confirm) {
            throw new BizException("请确认后再执行该操作");
        }
        jdbcUpdateInDatabase(context, schemaName,
                "DROP FUNCTION " + dialect.quoteIdentifier("dbo") + "." + dialect.quoteIdentifier(functionName));
    }

    @Override
    public List<Map<String, Object>> listTriggers(ConnectionContext context, String schemaName) {
        String sql = "SELECT o.name AS name, m.definition AS definition, o.type_desc AS type "
                + "FROM " + dialect.quotedDatabaseName(schemaName) + ".sys.triggers o "
                + "LEFT JOIN " + dialect.quotedDatabaseName(schemaName) + ".sys.sql_modules m ON m.object_id = o.object_id "
                + "ORDER BY o.name";
        return jdbcQuery(context, sql);
    }

    @Override
    public List<Map<String, Object>> listEvents(ConnectionContext context, String schemaName) {
        return List.of();
    }

    private List<Map<String, Object>> listProgrammableObjects(ConnectionContext context, String databaseName, String... types) {
        String inTypes = java.util.Arrays.stream(types)
                .map(type -> "'" + type + "'")
                .collect(Collectors.joining(", "));
        String quotedDatabase = dialect.quotedDatabaseName(databaseName);
        String sql = "SELECT o.name AS name, m.definition AS definition, o.type_desc AS type "
                + "FROM " + quotedDatabase + ".sys.objects o "
                + "LEFT JOIN " + quotedDatabase + ".sys.sql_modules m ON m.object_id = o.object_id "
                + "INNER JOIN " + quotedDatabase + ".sys.schemas s ON s.schema_id = o.schema_id "
                + "WHERE s.name = 'dbo' AND o.type IN (" + inTypes + ") "
                + "ORDER BY o.name";
        return jdbcQuery(context, sql);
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

    private int jdbcUpdateInDatabase(ConnectionContext context, String databaseName, String sql) {
        try (Connection conn = context.getDataSource().getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute(dialect.useDatabaseSql(databaseName));
            return stmt.executeUpdate(sql);
        } catch (SQLException ex) {
            throw new BizException("数据库操作失败：" + ex.getMessage());
        }
    }

    private <M, R> R withMapper(ConnectionContext context, Class<M> mapperType, Function<M, R> callback) {
        try (SqlSession session = context.getSqlSessionFactory().openSession(true)) {
            return callback.apply(session.getMapper(mapperType));
        }
    }
}
