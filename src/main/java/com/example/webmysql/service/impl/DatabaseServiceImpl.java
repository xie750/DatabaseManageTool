package com.example.webmysql.service.impl;

import com.example.webmysql.common.BizException;
import com.example.webmysql.db.ConnectionContext;
import com.example.webmysql.db.ConnectionRegistry;
import com.example.webmysql.db.DbFeature;
import com.example.webmysql.db.DbType;
import com.example.webmysql.dto.database.CreateDatabaseRequest;
import com.example.webmysql.dto.database.CreateFunctionRequest;
import com.example.webmysql.dto.database.UpdateDatabaseRequest;
import com.example.webmysql.security.MysqlCharsetValidator;
import com.example.webmysql.security.SqlIdentifierValidator;
import com.example.webmysql.service.DatabaseService;
import com.example.webmysql.vo.DatabaseVO;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class DatabaseServiceImpl implements DatabaseService {
    private static final Set<String> SYSTEM_SCHEMAS = Set.of("information_schema", "mysql", "performance_schema", "sys");
    private final ConnectionRegistry registry;

    public DatabaseServiceImpl(ConnectionRegistry registry) {
        this.registry = registry;
    }

    @Override
    public List<DatabaseVO> listDatabases(String connectionId) {
        ConnectionContext context = registry.require(connectionId);
        return context.getAdapter().listDatabases(context);
    }

    @Override
    public void createDatabase(String connectionId, CreateDatabaseRequest request) {
        ConnectionContext context = registry.require(connectionId);
        requireFeature(context, DbFeature.SCHEMA_CREATE);
        SqlIdentifierValidator.validate(request.getDatabaseName(), "数据库名");
        validateCharsetIfNeeded(context, request.getCharset(), request.getCollation());
        context.getAdapter().createDatabase(context, request.getDatabaseName(), request.getCharset(), request.getCollation());
    }

    @Override
    public void updateDatabase(String connectionId, String databaseName, UpdateDatabaseRequest request) {
        requireConfirm(request.getConfirm());
        ConnectionContext context = registry.require(connectionId);
        requireFeature(context, DbFeature.SCHEMA_CREATE);
        validateSchemaForWrite(databaseName);
        validateCharsetIfNeeded(context, request.getCharset(), request.getCollation());
        context.getAdapter().updateDatabase(context, databaseName, request.getCharset(), request.getCollation());
    }

    @Override
    public void dropDatabase(String connectionId, String databaseName, boolean confirm) {
        requireConfirm(confirm);
        ConnectionContext context = registry.require(connectionId);
        requireFeature(context, DbFeature.SCHEMA_DROP);
        validateSchemaForWrite(databaseName);
        context.getAdapter().dropDatabase(context, databaseName);
    }

    @Override
    public List<Map<String, Object>> listProcedures(String connectionId, String databaseName) {
        ConnectionContext context = registry.require(connectionId);
        return context.getAdapter().listProcedures(context, databaseName);
    }

    @Override
    public List<Map<String, Object>> listFunctions(String connectionId, String databaseName) {
        ConnectionContext context = registry.require(connectionId);
        return context.getAdapter().listFunctions(context, databaseName);
    }

    @Override
    public void createFunction(String connectionId, String databaseName, CreateFunctionRequest request) {
        ConnectionContext context = registry.require(connectionId);
        validateSchemaForWrite(databaseName);
        if (request == null || request.getFunctionDefinition() == null || request.getFunctionDefinition().isBlank()) {
            throw new BizException("函数定义 SQL 不能为空");
        }
        SqlIdentifierValidator.validate(request.getFunctionName(), "函数名");
        context.getAdapter().createFunction(context, databaseName, request.getFunctionName(), request.getFunctionDefinition());
    }

    @Override
    public void dropFunction(String connectionId, String databaseName, String functionName, boolean confirm) {
        requireConfirm(confirm);
        ConnectionContext context = registry.require(connectionId);
        validateSchemaForWrite(databaseName);
        SqlIdentifierValidator.validate(functionName, "函数名");
        context.getAdapter().dropFunction(context, databaseName, functionName, true);
    }

    @Override
    public List<Map<String, Object>> listTriggers(String connectionId, String databaseName) {
        ConnectionContext context = registry.require(connectionId);
        return context.getAdapter().listTriggers(context, databaseName);
    }

    @Override
    public List<Map<String, Object>> listEvents(String connectionId, String databaseName) {
        ConnectionContext context = registry.require(connectionId);
        return context.getAdapter().listEvents(context, databaseName);
    }

    private void validateSchemaForWrite(String databaseName) {
        SqlIdentifierValidator.validate(databaseName, "数据库名");
        if (SYSTEM_SCHEMAS.contains(databaseName.toLowerCase())) {
            throw new BizException("禁止操作系统库");
        }
    }

    private void validateCharsetIfNeeded(ConnectionContext context, String charset, String collation) {
        if (context.getDbType() == DbType.MYSQL) {
            MysqlCharsetValidator.validate(charset, collation);
        }
    }

    private void requireFeature(ConnectionContext context, DbFeature feature) {
        if (context.getSupportedFeatures() == null || !context.getSupportedFeatures().contains(feature)) {
            throw new BizException("当前数据库不支持该能力：" + feature.name());
        }
    }

    private void requireConfirm(Boolean confirm) {
        if (!Boolean.TRUE.equals(confirm)) {
            throw new BizException("请确认后再执行该操作");
        }
    }
}
