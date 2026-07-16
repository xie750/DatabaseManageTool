package com.example.webmysql.service.impl;

import com.example.webmysql.common.BizException;
import com.example.webmysql.db.ConnectionContext;
import com.example.webmysql.db.ConnectionRegistry;
import com.example.webmysql.db.DbFeature;
import com.example.webmysql.db.dialect.DbDialect;
import com.example.webmysql.dto.sql.SqlExecuteRequest;
import com.example.webmysql.dto.sql.SqlExecuteResponse;
import com.example.webmysql.dto.sql.SqlResultColumn;
import com.example.webmysql.dto.sql.SqlResultRow;
import com.example.webmysql.security.SqlIdentifierValidator;
import com.example.webmysql.security.SqlValidator;
import com.example.webmysql.service.SqlService;
import com.example.webmysql.vo.SqlHistoryVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class SqlServiceImpl implements SqlService {

    private static final int DEFAULT_PAGE_SIZE = 100;
    private static final int MAX_PAGE_SIZE = 500;
    private static final int EXECUTION_TIMEOUT_SECONDS = 30;

    private final ConnectionRegistry registry;
    private final SqlHistoryStore historyStore;

    public SqlServiceImpl(ConnectionRegistry registry, SqlHistoryStore historyStore) {
        this.registry = registry;
        this.historyStore = historyStore;
    }

    @Override
    public SqlExecuteResponse execute(String connectionId, SqlExecuteRequest request) {
        ConnectionContext context = registry.require(connectionId);
        if (context.getSupportedFeatures() == null || !context.getSupportedFeatures().contains(DbFeature.SQL_CONSOLE)) {
            throw new BizException("当前数据库不支持该能力：" + DbFeature.SQL_CONSOLE.name());
        }
        String sql = stripBatchSeparators(request.getSql());
        if (sql == null || sql.isBlank()) {
            throw new BizException("SQL 语句不能为空");
        }

        String databaseName = request.getDatabaseName();
        if (databaseName != null && !databaseName.isBlank()) {
            SqlIdentifierValidator.validate(databaseName, "数据库名");
        }

        int page = request.getPage() != null && request.getPage() > 0 ? request.getPage() : 1;
        int pageSize = request.getPageSize() != null
                ? Math.min(Math.max(request.getPageSize(), 1), MAX_PAGE_SIZE)
                : DEFAULT_PAGE_SIZE;

        long startTime = System.currentTimeMillis();
        SqlExecuteResponse response = new SqlExecuteResponse();
        response.setSuccess(false);
        response.setPage(page);
        response.setPageSize(pageSize);

        DataSource dataSource = context.getDataSource();
        DbDialect dialect = context.getAdapter().dialect();
        SqlValidator.validate(sql, dialect.allowSqlConsoleWrite());
        try (Connection conn = dataSource.getConnection()) {
            conn.setNetworkTimeout(
                    java.util.concurrent.Executors.newSingleThreadExecutor(),
                    EXECUTION_TIMEOUT_SECONDS * 1000
            );

            if (databaseName != null && !databaseName.isBlank()) {
                try (Statement stmt = conn.createStatement()) {
                    stmt.execute(dialect.useDatabaseSql(databaseName));
                }
            }

            String upperSql = sql.trim().toUpperCase(Locale.ROOT);

            if (upperSql.startsWith("SELECT") || upperSql.startsWith("WITH")) {
                executeSelect(conn, sql, pageSize, response, dialect);
            } else if (dialect.isQuerySqlAllowed(upperSql)) {
                executeShowOrDescribe(conn, sql, response);
            } else {
                executeUpdateStatement(conn, sql, response);
            }

            response.setSuccess(true);
            response.setElapsedMs(System.currentTimeMillis() - startTime);

        } catch (BizException e) {
            response.setError(e.getMessage());
            response.setElapsedMs(System.currentTimeMillis() - startTime);
            return response;
        } catch (SQLException e) {
            response.setError("SQL 执行失败：" + e.getMessage());
            response.setElapsedMs(System.currentTimeMillis() - startTime);
            return response;
        } catch (Exception e) {
            response.setError("执行出错：" + e.getMessage());
            response.setElapsedMs(System.currentTimeMillis() - startTime);
            return response;
        } finally {
            saveHistoryAsync(connectionId, sql, response);
        }

        return response;
    }

    private void executeSelect(Connection conn, String sql, int pageSize,
                               SqlExecuteResponse response, DbDialect dialect) throws SQLException {
        String countSql = buildCountSql(sql);
        long totalRows;
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(countSql)) {
            rs.next();
            totalRows = rs.getLong(1);
        }

        String pagedSql = dialect.buildPagedSql(sql, 1, SqlValidator.getMaxResultRows());

        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(pagedSql)) {

            ResultSetMetaData metaData = rs.getMetaData();
            int columnCount = metaData.getColumnCount();

            List<SqlResultColumn> columns = new ArrayList<>(columnCount);
            for (int i = 1; i <= columnCount; i++) {
                SqlResultColumn col = new SqlResultColumn();
                col.setName(metaData.getColumnLabel(i));
                col.setType(metaData.getColumnTypeName(i));
                col.setNullable(metaData.isNullable(i) == ResultSetMetaData.columnNullable);
                columns.add(col);
            }
            response.setColumns(columns);

            List<SqlResultRow> rows = new ArrayList<>();
            int maxRows = (int) Math.min(totalRows, SqlValidator.getMaxResultRows());
            for (int i = 0; i < maxRows && rs.next(); i++) {
                SqlResultRow row = new SqlResultRow();
                Map<String, Object> values = new LinkedHashMap<>(columnCount);
                for (int j = 1; j <= columnCount; j++) {
                    values.put(metaData.getColumnLabel(j), rs.getObject(j));
                }
                row.setValues(values);
                rows.add(row);
            }
            response.setRows(rows);
            response.setTotalRows(totalRows);
            response.setAffectedRows((int) Math.min(totalRows, Integer.MAX_VALUE));

            if (totalRows > SqlValidator.getMaxResultRows()) {
                response.setError("结果集过大，仅展示前 " + SqlValidator.getMaxResultRows() + " 行");
            }
        }
    }

    private void executeShowOrDescribe(Connection conn, String sql,
                                       SqlExecuteResponse response) throws SQLException {
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            ResultSetMetaData metaData = rs.getMetaData();
            int columnCount = metaData.getColumnCount();

            List<SqlResultColumn> columns = new ArrayList<>(columnCount);
            for (int i = 1; i <= columnCount; i++) {
                SqlResultColumn col = new SqlResultColumn();
                col.setName(metaData.getColumnLabel(i));
                col.setType(metaData.getColumnTypeName(i));
                col.setNullable(metaData.isNullable(i) == ResultSetMetaData.columnNullable);
                columns.add(col);
            }
            response.setColumns(columns);

            List<SqlResultRow> rows = new ArrayList<>();
            int count = 0;
            int maxRows = SqlValidator.getMaxResultRows();
            while (rs.next() && count < maxRows) {
                SqlResultRow row = new SqlResultRow();
                Map<String, Object> values = new LinkedHashMap<>(columnCount);
                for (int j = 1; j <= columnCount; j++) {
                    values.put(metaData.getColumnLabel(j), rs.getObject(j));
                }
                row.setValues(values);
                rows.add(row);
                count++;
            }
            response.setRows(rows);
            response.setTotalRows(count);
            response.setAffectedRows(count);

            if (count >= maxRows) {
                response.setError("结果集过大，仅展示前 " + maxRows + " 行");
            }
        }
    }

    private void executeUpdateStatement(Connection conn, String sql,
                                        SqlExecuteResponse response) throws SQLException {
        try (Statement stmt = conn.createStatement()) {
            boolean hasResultSet = stmt.execute(sql);
            if (hasResultSet) {
                readResultSet(stmt.getResultSet(), response);
                return;
            }
            int affectedRows = stmt.getUpdateCount();
            response.setColumns(List.of());
            response.setRows(List.of());
            response.setTotalRows(0);
            response.setAffectedRows(Math.max(affectedRows, 0));
        }
    }

    private void readResultSet(ResultSet rs, SqlExecuteResponse response) throws SQLException {
        try (rs) {
            ResultSetMetaData metaData = rs.getMetaData();
            int columnCount = metaData.getColumnCount();

            List<SqlResultColumn> columns = new ArrayList<>(columnCount);
            for (int i = 1; i <= columnCount; i++) {
                SqlResultColumn col = new SqlResultColumn();
                col.setName(metaData.getColumnLabel(i));
                col.setType(metaData.getColumnTypeName(i));
                col.setNullable(metaData.isNullable(i) == ResultSetMetaData.columnNullable);
                columns.add(col);
            }
            response.setColumns(columns);

            List<SqlResultRow> rows = new ArrayList<>();
            int count = 0;
            int maxRows = SqlValidator.getMaxResultRows();
            while (rs.next() && count < maxRows) {
                SqlResultRow row = new SqlResultRow();
                Map<String, Object> values = new LinkedHashMap<>(columnCount);
                for (int j = 1; j <= columnCount; j++) {
                    values.put(metaData.getColumnLabel(j), rs.getObject(j));
                }
                row.setValues(values);
                rows.add(row);
                count++;
            }
            response.setRows(rows);
            response.setTotalRows(count);
            response.setAffectedRows(count);

            if (count >= maxRows) {
                response.setError("结果集过大，仅展示前 " + maxRows + " 行");
            }
        }
    }

    private String buildCountSql(String originalSql) {
        String trimmed = originalSql.trim();
        if (trimmed.endsWith(";")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1).trim();
        }

        String upper = trimmed.toUpperCase();
        if (upper.contains(" GROUP BY ")) {
            return "SELECT COUNT(1) FROM (" + trimmed + ") AS __count_tbl";
        }

        if (upper.startsWith("SELECT ")) {
            int fromIndex = upper.indexOf(" FROM ");
            if (fromIndex > 0) {
                String fromClause = trimmed.substring(fromIndex);
                return "SELECT COUNT(1) " + fromClause;
            }
        }

        return "SELECT COUNT(1) FROM (" + trimmed + ") AS __count_tbl";
    }

    private void saveHistoryAsync(String connectionId, String sql, SqlExecuteResponse response) {
        try {
            SqlHistoryVO history = new SqlHistoryVO();
            history.setConnectionId(connectionId);
            history.setSql(sql);
            history.setExecutedAt(LocalDateTime.now());
            history.setAffectedRows((int) response.getAffectedRows());
            history.setElapsedMs(response.getElapsedMs());
            history.setSuccess(response.isSuccess());
            history.setError(response.getError());
            historyStore.insert(history);
        } catch (Exception e) {
            // 历史记录保存失败不影响主流程
        }
    }

    private String stripBatchSeparators(String sql) {
        if (sql == null) {
            return null;
        }
        return sql.replaceAll("(?im)^\\s*GO\\s*;?\\s*$", "").trim();
    }

    @Override
    public List<SqlHistoryVO> history(String connectionId) {
        return historyStore.findByConnectionId(connectionId);
    }

    @Override
    public void clearHistory(String connectionId) {
        historyStore.deleteByConnectionId(connectionId);
    }
}
