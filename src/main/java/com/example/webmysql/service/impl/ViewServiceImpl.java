package com.example.webmysql.service.impl;

import com.example.webmysql.common.BizException;
import com.example.webmysql.db.ConnectionContext;
import com.example.webmysql.db.ConnectionRegistry;
import com.example.webmysql.db.DbFeature;
import com.example.webmysql.dto.view.CreateViewRequest;
import com.example.webmysql.security.SqlIdentifierValidator;
import com.example.webmysql.service.ViewService;
import com.example.webmysql.vo.ViewVO;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

@Service
public class ViewServiceImpl implements ViewService {
    private static final Set<String> SYSTEM_SCHEMAS = Set.of("information_schema", "mysql", "performance_schema", "sys");
    private final ConnectionRegistry registry;

    public ViewServiceImpl(ConnectionRegistry registry) {
        this.registry = registry;
    }

    @Override
    public List<ViewVO> listViews(String connectionId, String databaseName) {
        ConnectionContext context = registry.require(connectionId);
        requireFeature(context);
        validateSchema(databaseName);
        return context.getAdapter().listViews(context, databaseName);
    }

    @Override
    public void createView(String connectionId, String databaseName, CreateViewRequest request) {
        ConnectionContext context = registry.require(connectionId);
        requireFeature(context);
        validateSchema(databaseName);
        SqlIdentifierValidator.validate(request.getViewName(), "视图名");
        if (request.getViewDefinition() == null || request.getViewDefinition().isBlank()) {
            throw new BizException("视图定义不能为空");
        }
        context.getAdapter().createView(context, databaseName, request.getViewName(), request.getViewDefinition(), request.getComment());
    }

    @Override
    public void dropView(String connectionId, String databaseName, String viewName, boolean confirm) {
        requireConfirm(confirm);
        ConnectionContext context = registry.require(connectionId);
        requireFeature(context);
        validateSchema(databaseName);
        SqlIdentifierValidator.validate(viewName, "视图名");
        context.getAdapter().dropView(context, databaseName, viewName, true);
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
        if (context.getSupportedFeatures() == null || !context.getSupportedFeatures().contains(DbFeature.VIEW_MANAGE)) {
            throw new BizException("当前数据库不支持该能力：" + DbFeature.VIEW_MANAGE.name());
        }
    }
}
