package com.example.webmysql.db.adapter;

import com.example.webmysql.common.PageResult;
import com.example.webmysql.db.ConnectionContext;
import com.example.webmysql.db.DbFeature;
import com.example.webmysql.db.DbType;
import com.example.webmysql.db.dialect.DbDialect;
import com.example.webmysql.dto.table.CreateTableRequest;
import com.example.webmysql.dto.table.UpdateTableRequest;
import com.example.webmysql.vo.ColumnVO;
import com.example.webmysql.vo.DatabaseVO;
import com.example.webmysql.vo.TableVO;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public interface DbAdapter {
    DbType dbType();

    DbDialect dialect();

    Set<DbFeature> supportedFeatures();

    List<DatabaseVO> listDatabases(ConnectionContext context);

    int createDatabase(ConnectionContext context, String schemaName, String charset, String collation);

    int updateDatabase(ConnectionContext context, String schemaName, String charset, String collation);

    int dropDatabase(ConnectionContext context, String schemaName);

    List<TableVO> listTables(ConnectionContext context, String schemaName);

    List<ColumnVO> listColumns(ConnectionContext context, String schemaName, String tableName);

    String findTableComment(ConnectionContext context, String schemaName, String tableName);

    Optional<String> findPrimaryKey(ConnectionContext context, String schemaName, String tableName);

    int createTable(ConnectionContext context, String schemaName, CreateTableRequest request);

    int updateTable(ConnectionContext context, String schemaName, String tableName, UpdateTableRequest request);

    int dropTable(ConnectionContext context, String schemaName, String tableName);

    PageResult<Map<String, Object>> pageRows(ConnectionContext context, String schemaName, String tableName, int page, int pageSize);

    int insertRow(ConnectionContext context, String schemaName, String tableName, Map<String, Object> row);

    int updateRowByPk(ConnectionContext context, String schemaName, String tableName, String primaryKey, Object primaryValue, Map<String, Object> row);

    int deleteRowByPk(ConnectionContext context, String schemaName, String tableName, String primaryKey, Object primaryValue);
}
