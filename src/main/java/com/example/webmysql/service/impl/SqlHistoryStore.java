package com.example.webmysql.service.impl;

import com.example.webmysql.common.BizException;
import com.example.webmysql.db.ConnectionContext;
import com.example.webmysql.db.ConnectionRegistry;
import com.example.webmysql.system.SystemDatabase;
import com.example.webmysql.vo.SqlHistoryVO;
import org.springframework.stereotype.Component;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Component
public class SqlHistoryStore {
    private static final int MAX_HISTORY_PER_CONNECTION = 100;

    private final ConnectionRegistry registry;
    private final SystemDatabase systemDatabase;

    public SqlHistoryStore(ConnectionRegistry registry, SystemDatabase systemDatabase) {
        this.registry = registry;
        this.systemDatabase = systemDatabase;
    }

    public void insert(SqlHistoryVO history) {
        String connectionKey = resolveConnectionKey(history.getConnectionId());
        String sql = """
                INSERT INTO sql_history
                    (connection_key, connection_id, sql, executed_at, affected_rows, elapsed_ms, success, error)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (Connection connection = systemDatabase.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, connectionKey);
            statement.setString(2, history.getConnectionId());
            statement.setString(3, history.getSql());
            statement.setString(4, history.getExecutedAt().toString());
            statement.setInt(5, history.getAffectedRows());
            statement.setLong(6, history.getElapsedMs());
            statement.setInt(7, history.isSuccess() ? 1 : 0);
            statement.setString(8, history.getError());
            statement.executeUpdate();
            trimHistory(connection, connectionKey);
        } catch (SQLException ex) {
            throw new BizException("保存查询历史失败：" + ex.getMessage());
        }
    }

    public List<SqlHistoryVO> findByConnectionId(String connectionId) {
        String connectionKey = resolveConnectionKey(connectionId);
        String sql = """
                SELECT id, connection_id, sql, executed_at, affected_rows, elapsed_ms, success, error
                FROM sql_history
                WHERE connection_key = ?
                ORDER BY executed_at DESC, id DESC
                LIMIT ?
                """;
        try (Connection connection = systemDatabase.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, connectionKey);
            statement.setInt(2, MAX_HISTORY_PER_CONNECTION);
            try (ResultSet rs = statement.executeQuery()) {
                List<SqlHistoryVO> histories = new ArrayList<>();
                while (rs.next()) {
                    SqlHistoryVO history = new SqlHistoryVO();
                    history.setId(rs.getLong("id"));
                    history.setConnectionId(rs.getString("connection_id"));
                    history.setSql(rs.getString("sql"));
                    history.setExecutedAt(LocalDateTime.parse(rs.getString("executed_at")));
                    history.setAffectedRows(rs.getInt("affected_rows"));
                    history.setElapsedMs(rs.getLong("elapsed_ms"));
                    history.setSuccess(rs.getInt("success") == 1);
                    history.setError(rs.getString("error"));
                    histories.add(history);
                }
                return histories;
            }
        } catch (SQLException ex) {
            throw new BizException("读取查询历史失败：" + ex.getMessage());
        }
    }

    public void deleteByConnectionId(String connectionId) {
        String connectionKey = resolveConnectionKey(connectionId);
        String sql = "DELETE FROM sql_history WHERE connection_key = ?";
        try (Connection connection = systemDatabase.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, connectionKey);
            statement.executeUpdate();
        } catch (SQLException ex) {
            throw new BizException("清除查询历史失败：" + ex.getMessage());
        }
    }

    private void trimHistory(Connection connection, String connectionKey) throws SQLException {
        String sql = """
                DELETE FROM sql_history
                WHERE connection_key = ?
                  AND id NOT IN (
                    SELECT id FROM sql_history
                    WHERE connection_key = ?
                    ORDER BY executed_at DESC, id DESC
                    LIMIT ?
                  )
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, connectionKey);
            statement.setString(2, connectionKey);
            statement.setInt(3, MAX_HISTORY_PER_CONNECTION);
            statement.executeUpdate();
        }
    }

    private String resolveConnectionKey(String connectionId) {
        ConnectionContext context = registry.require(connectionId);
        return context.getConnectionKey();
    }
}
