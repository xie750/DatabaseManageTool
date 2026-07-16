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
import com.example.webmysql.vo.IndexVO;
import com.example.webmysql.vo.TableVO;
import com.example.webmysql.vo.ViewVO;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public interface DbAdapter {
    // ─── 基础属性 ───────────────────────────────
    DbType dbType();

    DbDialect dialect();

    Set<DbFeature> supportedFeatures();

    // ─── 数据库/模式管理 ──────────────────────────
    List<DatabaseVO> listDatabases(ConnectionContext context);

    int createDatabase(ConnectionContext context, String schemaName, String charset, String collation);

    int updateDatabase(ConnectionContext context, String schemaName, String charset, String collation);

    int dropDatabase(ConnectionContext context, String schemaName);

    // ─── 数据表管理 ──────────────────────────────
    List<TableVO> listTables(ConnectionContext context, String schemaName);

    List<ColumnVO> listColumns(ConnectionContext context, String schemaName, String tableName);

    String findTableComment(ConnectionContext context, String schemaName, String tableName);

    Optional<String> findPrimaryKey(ConnectionContext context, String schemaName, String tableName);

    int createTable(ConnectionContext context, String schemaName, CreateTableRequest request);

    int updateTable(ConnectionContext context, String schemaName, String tableName, UpdateTableRequest request);

    int dropTable(ConnectionContext context, String schemaName, String tableName);

    // ─── 行数据操作 ──────────────────────────────
    PageResult<Map<String, Object>> pageRows(ConnectionContext context, String schemaName, String tableName, int page, int pageSize);

    int insertRow(ConnectionContext context, String schemaName, String tableName, Map<String, Object> row);

    int updateRowByPk(ConnectionContext context, String schemaName, String tableName, String primaryKey, Object primaryValue, Map<String, Object> row);

    int deleteRowByPk(ConnectionContext context, String schemaName, String tableName, String primaryKey, Object primaryValue);

    // ─── 视图管理 ────────────────────────────────
    List<ViewVO> listViews(ConnectionContext context, String schemaName);

    String createView(ConnectionContext context, String schemaName, String viewName, String viewDefinition, String comment);

    void dropView(ConnectionContext context, String schemaName, String viewName, boolean confirm);

    // ─── 索引管理 ────────────────────────────────
    List<IndexVO> listIndexes(ConnectionContext context, String schemaName, String tableName);

    void createIndex(ConnectionContext context, String schemaName, String tableName, String indexName, String indexType, List<String> columnNames, boolean unique);

    void dropIndex(ConnectionContext context, String schemaName, String tableName, String indexName, boolean confirm);

    // ─── 数据库对象浏览（只读展示） ─────────────
    List<java.util.Map<String, Object>> listProcedures(ConnectionContext context, String schemaName);

    List<java.util.Map<String, Object>> listFunctions(ConnectionContext context, String schemaName);

    void createFunction(ConnectionContext context, String schemaName, String functionName, String functionDefinition);

    void dropFunction(ConnectionContext context, String schemaName, String functionName, boolean confirm);

    List<java.util.Map<String, Object>> listTriggers(ConnectionContext context, String schemaName);

    List<java.util.Map<String, Object>> listEvents(ConnectionContext context, String schemaName);
}
