package com.example.webmysql.service.impl;

import com.example.webmysql.common.BizException;
import com.example.webmysql.db.ConnectionContext;
import com.example.webmysql.db.ConnectionRegistry;
import com.example.webmysql.dto.table.ColumnDefinition;
import com.example.webmysql.dto.table.CreateTableRequest;
import com.example.webmysql.dto.table.UpdateTableRequest;
import com.example.webmysql.security.MysqlTypeValidator;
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
        SqlIdentifierValidator.validate(databaseName, "数据库名");
        return context.getAdapter().listTables(context, databaseName);
    }

    @Override
    public TableDetailVO getTable(String connectionId, String databaseName, String tableName) {
        ConnectionContext context = registry.require(connectionId);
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
        SqlIdentifierValidator.validate(databaseName, "数据库名");
        SqlIdentifierValidator.validate(request.getTableName(), "表名");
        validateColumns(request.getColumns());
        context.getAdapter().createTable(context, databaseName, request);
    }

    @Override
    public void updateTable(String connectionId, String databaseName, String tableName, UpdateTableRequest request) {
        requireConfirm(request.getConfirm());
        ConnectionContext context = registry.require(connectionId);
        validateSchemaAndTable(databaseName, tableName);
        if (request.getNewTableName() != null && !request.getNewTableName().isBlank()) {
            SqlIdentifierValidator.validate(request.getNewTableName(), "新表名");
        }
        context.getAdapter().updateTable(context, databaseName, tableName, request);
    }

    @Override
    public void dropTable(String connectionId, String databaseName, String tableName, boolean confirm) {
        requireConfirm(confirm);
        ConnectionContext context = registry.require(connectionId);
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
            MysqlTypeValidator.validate(column);
        }
    }

    private void requireConfirm(Boolean confirm) {
        if (!Boolean.TRUE.equals(confirm)) {
            throw new BizException("请确认后再执行该操作");
        }
    }
}
