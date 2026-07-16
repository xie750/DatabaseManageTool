package com.example.webmysql.service.impl;

import com.example.webmysql.common.BizException;
import com.example.webmysql.db.ConnectionContext;
import com.example.webmysql.db.ConnectionRegistry;
import com.example.webmysql.dto.sql.CreateSavedQueryRequest;
import com.example.webmysql.dto.sql.UpdateSavedQueryRequest;
import com.example.webmysql.security.SqlIdentifierValidator;
import com.example.webmysql.service.SavedQueryService;
import com.example.webmysql.system.SystemDatabase;
import com.example.webmysql.vo.SavedQueryVO;
import org.springframework.stereotype.Service;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class SavedQueryServiceImpl implements SavedQueryService {
    private final ConnectionRegistry registry;
    private final SystemDatabase systemDatabase;

    public SavedQueryServiceImpl(ConnectionRegistry registry, SystemDatabase systemDatabase) {
        this.registry = registry;
        this.systemDatabase = systemDatabase;
    }

    @Override
    public List<SavedQueryVO> list(String connectionId, String databaseName) {
        String connectionKey = resolveConnectionKey(connectionId);
        validateDatabaseName(databaseName);
        String sql = """
                SELECT id, database_name, name, sql_text, created_at, updated_at
                FROM saved_query
                WHERE connection_key = ? AND database_name = ?
                ORDER BY updated_at DESC, id DESC
                """;
        try (Connection connection = systemDatabase.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, connectionKey);
            statement.setString(2, databaseName);
            try (ResultSet rs = statement.executeQuery()) {
                List<SavedQueryVO> queries = new ArrayList<>();
                while (rs.next()) {
                    queries.add(mapSavedQuery(rs));
                }
                return queries;
            }
        } catch (SQLException ex) {
            throw new BizException("读取保存查询失败：" + ex.getMessage());
        }
    }

    @Override
    public SavedQueryVO create(String connectionId, String databaseName, CreateSavedQueryRequest request) {
        String connectionKey = resolveConnectionKey(connectionId);
        validateDatabaseName(databaseName);
        String name = requireName(request.getName());
        String sqlText = requireSqlText(request.getSqlText());
        LocalDateTime now = LocalDateTime.now();
        String sql = """
                INSERT INTO saved_query (connection_key, database_name, name, sql_text, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """;
        try (Connection connection = systemDatabase.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, connectionKey);
            statement.setString(2, databaseName);
            statement.setString(3, name);
            statement.setString(4, sqlText);
            statement.setString(5, now.toString());
            statement.setString(6, now.toString());
            statement.executeUpdate();
            return findById(connectionKey, databaseName, lastInsertId(connection));
        } catch (SQLException ex) {
            if (isUniqueConflict(ex)) {
                throw new BizException("同名查询已存在");
            }
            throw new BizException("保存查询失败：" + ex.getMessage());
        }
    }

    @Override
    public SavedQueryVO update(String connectionId, String databaseName, Long queryId, UpdateSavedQueryRequest request) {
        String connectionKey = resolveConnectionKey(connectionId);
        validateDatabaseName(databaseName);
        String name = requireName(request.getName());
        String sqlText = requireSqlText(request.getSqlText());
        String sql = """
                UPDATE saved_query
                SET name = ?, sql_text = ?, updated_at = ?
                WHERE id = ? AND connection_key = ? AND database_name = ?
                """;
        try (Connection connection = systemDatabase.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, name);
            statement.setString(2, sqlText);
            statement.setString(3, LocalDateTime.now().toString());
            statement.setLong(4, queryId);
            statement.setString(5, connectionKey);
            statement.setString(6, databaseName);
            int affected = statement.executeUpdate();
            if (affected == 0) {
                throw new BizException("保存查询不存在");
            }
            return findById(connectionKey, databaseName, queryId);
        } catch (SQLException ex) {
            if (isUniqueConflict(ex)) {
                throw new BizException("同名查询已存在");
            }
            throw new BizException("更新保存查询失败：" + ex.getMessage());
        }
    }

    @Override
    public void delete(String connectionId, String databaseName, Long queryId) {
        String connectionKey = resolveConnectionKey(connectionId);
        validateDatabaseName(databaseName);
        String sql = "DELETE FROM saved_query WHERE id = ? AND connection_key = ? AND database_name = ?";
        try (Connection connection = systemDatabase.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, queryId);
            statement.setString(2, connectionKey);
            statement.setString(3, databaseName);
            statement.executeUpdate();
        } catch (SQLException ex) {
            throw new BizException("删除保存查询失败：" + ex.getMessage());
        }
    }

    private SavedQueryVO findById(String connectionKey, String databaseName, Long queryId) {
        String sql = """
                SELECT id, database_name, name, sql_text, created_at, updated_at
                FROM saved_query
                WHERE id = ? AND connection_key = ? AND database_name = ?
                """;
        try (Connection connection = systemDatabase.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, queryId);
            statement.setString(2, connectionKey);
            statement.setString(3, databaseName);
            try (ResultSet rs = statement.executeQuery()) {
                if (rs.next()) {
                    return mapSavedQuery(rs);
                }
            }
            throw new BizException("保存查询不存在");
        } catch (SQLException ex) {
            throw new BizException("读取保存查询失败：" + ex.getMessage());
        }
    }

    private long lastInsertId(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT last_insert_rowid()");
             ResultSet rs = statement.executeQuery()) {
            if (rs.next()) {
                return rs.getLong(1);
            }
        }
        throw new BizException("保存查询失败：未返回记录 ID");
    }

    private String resolveConnectionKey(String connectionId) {
        ConnectionContext context = registry.require(connectionId);
        return context.getConnectionKey();
    }

    private void validateDatabaseName(String databaseName) {
        SqlIdentifierValidator.validate(databaseName, "数据库名");
    }

    private String requireName(String name) {
        if (name == null || name.isBlank()) {
            throw new BizException("查询名称不能为空");
        }
        String trimmed = name.trim();
        if (trimmed.length() > 120) {
            throw new BizException("查询名称不能超过 120 个字符");
        }
        return trimmed;
    }

    private String requireSqlText(String sqlText) {
        if (sqlText == null || sqlText.isBlank()) {
            throw new BizException("SQL 内容不能为空");
        }
        return sqlText.trim();
    }

    private boolean isUniqueConflict(SQLException ex) {
        return ex.getMessage() != null && ex.getMessage().toLowerCase().contains("unique");
    }

    private SavedQueryVO mapSavedQuery(ResultSet rs) throws SQLException {
        SavedQueryVO query = new SavedQueryVO();
        query.setId(rs.getLong("id"));
        query.setDatabaseName(rs.getString("database_name"));
        query.setName(rs.getString("name"));
        query.setSqlText(rs.getString("sql_text"));
        query.setCreatedAt(LocalDateTime.parse(rs.getString("created_at")));
        query.setUpdatedAt(LocalDateTime.parse(rs.getString("updated_at")));
        return query;
    }
}
