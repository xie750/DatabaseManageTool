package com.example.webmysql.service.impl;

import com.example.webmysql.common.BizException;
import com.example.webmysql.db.ConnectionContext;
import com.example.webmysql.db.ConnectionRegistry;
import com.example.webmysql.db.DbFeature;
import com.example.webmysql.dto.index.CreateIndexRequest;
import com.example.webmysql.security.SqlIdentifierValidator;
import com.example.webmysql.service.IndexService;
import com.example.webmysql.vo.IndexVO;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

@Service
public class IndexServiceImpl implements IndexService {
    private static final Set<String> SYSTEM_SCHEMAS = Set.of("information_schema", "mysql", "performance_schema", "sys");
    private final ConnectionRegistry registry;

    public IndexServiceImpl(ConnectionRegistry registry) {
        this.registry = registry;
    }

    @Override
    public List<IndexVO> listIndexes(String connectionId, String databaseName, String tableName) {
        ConnectionContext context = registry.require(connectionId);
        requireFeature(context);
        validateSchema(databaseName);
        SqlIdentifierValidator.validate(tableName, "表名");
        return context.getAdapter().listIndexes(context, databaseName, tableName);
    }

    @Override
    public void createIndex(String connectionId, String databaseName, String tableName, CreateIndexRequest request) {
        ConnectionContext context = registry.require(connectionId);
        requireFeature(context);
        validateSchema(databaseName);
        SqlIdentifierValidator.validate(tableName, "表名");
        SqlIdentifierValidator.validate(request.getIndexName(), "索引名");
        if (request.getColumnNames() == null || request.getColumnNames().isEmpty()) {
            throw new BizException("索引字段不能为空");
        }
        for (String col : request.getColumnNames()) {
            SqlIdentifierValidator.validate(col, "索引字段名");
        }
        context.getAdapter().createIndex(context, databaseName, tableName, request.getIndexName(),
                request.getIndexType(), request.getColumnNames(), Boolean.TRUE.equals(request.getUnique()));
    }

    @Override
    public void dropIndex(String connectionId, String databaseName, String tableName, String indexName, boolean confirm) {
        requireConfirm(confirm);
        ConnectionContext context = registry.require(connectionId);
        requireFeature(context);
        validateSchema(databaseName);
        SqlIdentifierValidator.validate(tableName, "表名");
        SqlIdentifierValidator.validate(indexName, "索引名");
        context.getAdapter().dropIndex(context, databaseName, tableName, indexName, true);
    }

    private void validateSchema(String databaseName) {
        SqlIdentifierValidator.validate(databaseName, "数据库名");
        if (SYSTEM_SCHEMAS.contains(databaseName)) {
            throw new BizException("禁止操作系统库");
        }
    }

    private void requireConfirm(Boolean confirm) {
        if (!Boolean.TRUE.equals(confirm)) {
            throw new BizException("请确认后再执行该操作");
        }
    }

    private void requireFeature(ConnectionContext context) {
        if (context.getSupportedFeatures() == null || !context.getSupportedFeatures().contains(DbFeature.INDEX_MANAGE)) {
            throw new BizException("当前数据库不支持该能力：" + DbFeature.INDEX_MANAGE.name());
        }
    }
}
