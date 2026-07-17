package com.example.webmysql.service.impl;

import com.example.webmysql.common.BizException;
import com.example.webmysql.common.PageResult;
import com.example.webmysql.db.ConnectionContext;
import com.example.webmysql.db.ConnectionRegistry;
import com.example.webmysql.db.DbFeature;
import com.example.webmysql.dto.data.RowCreateRequest;
import com.example.webmysql.dto.data.RowDeleteRequest;
import com.example.webmysql.dto.data.RowUpdateRequest;
import com.example.webmysql.security.SqlIdentifierValidator;
import com.example.webmysql.service.DataService;
import com.example.webmysql.vo.ColumnVO;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class DataServiceImpl implements DataService {
    private final ConnectionRegistry registry;

    public DataServiceImpl(ConnectionRegistry registry) {
        this.registry = registry;
    }

    @Override
    public PageResult<Map<String, Object>> pageRows(String connectionId, String databaseName, String tableName, int page, int pageSize) {
        ConnectionContext context = registry.require(connectionId);
        requireFeature(context, DbFeature.ROW_QUERY);
        validateSchemaAndTable(databaseName, tableName);
        int safePage = Math.max(page, 1);
        int safePageSize = Math.min(Math.max(pageSize, 1), 100);
        return context.getAdapter().pageRows(context, databaseName, tableName, safePage, safePageSize);
    }

    @Override
    public void insertRow(String connectionId, String databaseName, String tableName, RowCreateRequest request) {
        ConnectionContext context = registry.require(connectionId);
        requireFeature(context, DbFeature.ROW_INSERT);
        validateSchemaAndTable(databaseName, tableName);
        Map<String, Object> row = filterRow(context, databaseName, tableName, request.getRow(), null, true);
        context.getAdapter().insertRow(context, databaseName, tableName, row);
    }

    @Override
    public void updateRow(String connectionId, String databaseName, String tableName, RowUpdateRequest request) {
        requireConfirm(request.getConfirm());
        ConnectionContext context = registry.require(connectionId);
        requireFeature(context, DbFeature.ROW_UPDATE);
        validateSchemaAndTable(databaseName, tableName);
        String primaryKey = requirePrimaryKey(context, databaseName, tableName, request.getPrimaryKey());
        Map<String, Object> row = filterRow(context, databaseName, tableName, request.getRow(), primaryKey, false);
        context.getAdapter().updateRowByPk(context, databaseName, tableName, primaryKey, request.getPrimaryValue(), row);
    }

    @Override
    public void deleteRow(String connectionId, String databaseName, String tableName, RowDeleteRequest request) {
        requireConfirm(request.getConfirm());
        ConnectionContext context = registry.require(connectionId);
        requireFeature(context, DbFeature.ROW_DELETE);
        validateSchemaAndTable(databaseName, tableName);
        String primaryKey = requirePrimaryKey(context, databaseName, tableName, request.getPrimaryKey());
        context.getAdapter().deleteRowByPk(context, databaseName, tableName, primaryKey, request.getPrimaryValue());
    }

    private Map<String, Object> filterRow(ConnectionContext context,
                                          String databaseName,
                                          String tableName,
                                          Map<String, Object> row,
                                          String primaryKey,
                                          boolean insert) {
        if (row == null || row.isEmpty()) {
            throw new BizException("行数据不能为空");
        }
        List<ColumnVO> columns = context.getAdapter().listColumns(context, databaseName, tableName);
        Map<String, ColumnVO> columnsByName = columns.stream()
                .collect(Collectors.toMap(ColumnVO::getName, column -> column, (first, second) -> first, LinkedHashMap::new));
        Set<String> realColumns = columnsByName.keySet();
        Set<String> autoIncrementColumns = columns.stream()
                .filter(column -> Boolean.TRUE.equals(column.getAutoIncrement()))
                .map(ColumnVO::getName)
                .collect(Collectors.toSet());
        Map<String, Object> filtered = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : row.entrySet()) {
            SqlIdentifierValidator.validate(entry.getKey(), "字段名");
            if (!realColumns.contains(entry.getKey())) {
                continue;
            }
            if (!insert && entry.getKey().equals(primaryKey)) {
                continue;
            }
            if (insert && autoIncrementColumns.contains(entry.getKey())
                    && (entry.getValue() == null || String.valueOf(entry.getValue()).isBlank())) {
                continue;
            }
            ColumnVO column = columnsByName.get(entry.getKey());
            if (insert && isBlankValue(entry.getValue())
                    && (Boolean.TRUE.equals(column.getNullable()) || column.getDefaultValue() != null)) {
                continue;
            }
            filtered.put(entry.getKey(), normalizeRowValue(column, entry.getValue()));
        }
        if (filtered.isEmpty()) {
            throw new BizException("没有可保存的有效字段");
        }
        return filtered;
    }

    private Object normalizeRowValue(ColumnVO column, Object value) {
        if (!isBlankValue(value)) {
            return value;
        }
        if (Boolean.TRUE.equals(column.getNullable())) {
            return null;
        }
        return value;
    }

    private boolean isBlankValue(Object value) {
        return value instanceof String text && text.isBlank();
    }

    private String requirePrimaryKey(ConnectionContext context, String databaseName, String tableName, String requestPrimaryKey) {
        String realPrimaryKey = context.getAdapter()
                .findPrimaryKey(context, databaseName, tableName)
                .orElseThrow(() -> new BizException("当前表没有主键，不支持可靠的行级修改或删除"));
        if (requestPrimaryKey == null || !realPrimaryKey.equals(requestPrimaryKey)) {
            throw new BizException("主键字段不正确");
        }
        return realPrimaryKey;
    }

    private void validateSchemaAndTable(String databaseName, String tableName) {
        SqlIdentifierValidator.validate(databaseName, "数据库名");
        SqlIdentifierValidator.validate(tableName, "表名");
    }

    private void requireConfirm(Boolean confirm) {
        if (!Boolean.TRUE.equals(confirm)) {
            throw new BizException("请确认后再执行该操作");
        }
    }

    private void requireFeature(ConnectionContext context, DbFeature feature) {
        if (context.getSupportedFeatures() == null || !context.getSupportedFeatures().contains(feature)) {
            throw new BizException("当前数据库不支持该能力：" + feature.name());
        }
    }
}
