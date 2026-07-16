package com.example.webmysql.service.impl;

import com.example.webmysql.common.BizException;
import com.example.webmysql.db.ConnectionContext;
import com.example.webmysql.db.ConnectionRegistry;
import com.example.webmysql.db.DbFeature;
import com.example.webmysql.dto.table.ColumnDefinition;
import com.example.webmysql.dto.table.CreateTableRequest;
import com.example.webmysql.dto.table.TableOperation;
import com.example.webmysql.dto.table.TableOperationType;
import com.example.webmysql.dto.table.UpdateTableRequest;
import com.example.webmysql.security.SqlIdentifierValidator;
import com.example.webmysql.service.TableService;
import com.example.webmysql.vo.ColumnVO;
import com.example.webmysql.vo.TableDetailVO;
import com.example.webmysql.vo.TableVO;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class TableServiceImpl implements TableService {
    private final ConnectionRegistry registry;

    public TableServiceImpl(ConnectionRegistry registry) {
        this.registry = registry;
    }

    @Override
    public List<TableVO> listTables(String connectionId, String databaseName) {
        ConnectionContext context = registry.require(connectionId);
        requireFeature(context, DbFeature.TABLE_LIST);
        SqlIdentifierValidator.validate(databaseName, "数据库名");
        return context.getAdapter().listTables(context, databaseName);
    }

    @Override
    public TableDetailVO getTable(String connectionId, String databaseName, String tableName) {
        ConnectionContext context = registry.require(connectionId);
        requireFeature(context, DbFeature.TABLE_LIST);
        validateSchemaAndTable(databaseName, tableName);
        List<ColumnVO> columns = context.getAdapter().listColumns(context, databaseName, tableName);
        TableDetailVO vo = new TableDetailVO();
        vo.setTableName(tableName);
        vo.setComment(context.getAdapter().findTableComment(context, databaseName, tableName));
        vo.setColumns(columns);
        return vo;
    }

    @Override
    public void createTable(String connectionId, String databaseName, CreateTableRequest request) {
        ConnectionContext context = registry.require(connectionId);
        requireFeature(context, DbFeature.TABLE_CREATE);
        SqlIdentifierValidator.validate(databaseName, "数据库名");
        SqlIdentifierValidator.validate(request.getTableName(), "表名");
        validateColumns(request.getColumns());
        context.getAdapter().createTable(context, databaseName, request);
    }

    @Override
    public void updateTable(String connectionId, String databaseName, String tableName, UpdateTableRequest request) {
        requireConfirm(request.getConfirm());
        ConnectionContext context = registry.require(connectionId);
        requireFeature(context, DbFeature.TABLE_ALTER);
        validateSchemaAndTable(databaseName, tableName);

        if (request.getOperations() == null || request.getOperations().isEmpty()) {
            throw new BizException("至少需要包含一个修改操作");
        }

        // 校验每个操作的参数
        for (TableOperation op : request.getOperations()) {
            validateOperation(op);
        }

        context.getAdapter().updateTable(context, databaseName, tableName, request);
    }

    private void validateOperation(TableOperation op) {
        if (op.getType() == null) {
            throw new BizException("操作类型不能为空");
        }
        ColumnDefinition col = op.getColumn();

        switch (op.getType()) {
            case ADD_COLUMN -> {
                requireColumnName(col, "新增字段");
                requireDataType(col, "新增字段");
            }
            case DROP_COLUMN -> {
                requireColumnName(col, "删除字段");
            }
            case MODIFY_COLUMN -> {
                requireColumnName(col, "修改字段");
                requireDataType(col, "修改字段");
            }
            case RENAME_TABLE -> {
                requireColumnName(col, "新表名");
                SqlIdentifierValidator.validate(col.getName(), "新表名");
            }
            case SET_COMMENT -> {
                if (col == null || col.getComment() == null || col.getComment().isBlank()) {
                    throw new BizException("SET_COMMENT 操作需要提供 comment 字段");
                }
            }
        }
    }

    private void requireColumnName(ColumnDefinition col, String label) {
        if (col == null || col.getName() == null || col.getName().isBlank()) {
            throw new BizException(label + "需要指定字段名（column.name）");
        }
        SqlIdentifierValidator.validate(col.getName(), label);
    }

    private void requireDataType(ColumnDefinition col, String label) {
        if (col.getDataType() == null || col.getDataType().isBlank()) {
            throw new BizException(label + "需要指定字段类型（column.dataType）");
        }
    }

    @Override
    public void dropTable(String connectionId, String databaseName, String tableName, boolean confirm) {
        requireConfirm(confirm);
        ConnectionContext context = registry.require(connectionId);
        requireFeature(context, DbFeature.TABLE_DROP);
        validateSchemaAndTable(databaseName, tableName);
        context.getAdapter().dropTable(context, databaseName, tableName);
    }

    private void validateSchemaAndTable(String databaseName, String tableName) {
        SqlIdentifierValidator.validate(databaseName, "数据库名");
        SqlIdentifierValidator.validate(tableName, "表名");
    }

    private void validateColumns(List<ColumnDefinition> columns) {
        if (columns == null || columns.isEmpty()) {
            throw new BizException("至少需要一个字段");
        }
        Set<String> names = new HashSet<>();
        for (ColumnDefinition column : columns) {
            SqlIdentifierValidator.validate(column.getName(), "字段名");
            if (!names.add(column.getName())) {
                throw new BizException("字段名重复：" + column.getName());
            }
        }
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
