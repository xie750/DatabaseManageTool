package com.example.webmysql.db.mysql;

import com.example.webmysql.common.PageResult;
import com.example.webmysql.db.ConnectionContext;
import com.example.webmysql.db.DbFeature;
import com.example.webmysql.db.DbType;
import com.example.webmysql.db.adapter.DbAdapter;
import com.example.webmysql.db.dialect.DbDialect;
import com.example.webmysql.dto.table.CreateTableRequest;
import com.example.webmysql.dto.table.UpdateTableRequest;
import com.example.webmysql.mapper.DataMapper;
import com.example.webmysql.mapper.DatabaseMapper;
import com.example.webmysql.mapper.MetadataMapper;
import com.example.webmysql.mapper.TableMapper;
import com.example.webmysql.vo.ColumnVO;
import com.example.webmysql.vo.DatabaseVO;
import com.example.webmysql.vo.TableVO;
import org.apache.ibatis.session.SqlSession;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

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
                DbFeature.ROW_DELETE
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
        int affected = 0;
        String currentTableName = tableName;
        if (request.getNewTableName() != null && !request.getNewTableName().isBlank()
                && !request.getNewTableName().equals(tableName)) {
            String oldFullName = dialect.fullTableName(schemaName, tableName);
            String newFullName = dialect.fullTableName(schemaName, request.getNewTableName());
            affected += withMapper(context, TableMapper.class, mapper -> mapper.renameTable(oldFullName, newFullName));
            currentTableName = request.getNewTableName();
        }
        if (request.getComment() != null) {
            String fullName = dialect.fullTableName(schemaName, currentTableName);
            affected += withMapper(context, TableMapper.class, mapper -> mapper.alterTableComment(fullName, request.getComment()));
        }
        return affected;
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

    private <M, R> R withMapper(ConnectionContext context, Class<M> mapperType, Function<M, R> callback) {
        try (SqlSession session = context.getSqlSessionFactory().openSession(true)) {
            return callback.apply(session.getMapper(mapperType));
        }
    }
}
