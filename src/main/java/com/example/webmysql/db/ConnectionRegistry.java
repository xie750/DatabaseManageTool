package com.example.webmysql.db;

import com.example.webmysql.common.BizException;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class ConnectionRegistry {
    private final Map<String, ConnectionContext> contexts = new ConcurrentHashMap<>();

    public void put(ConnectionContext context) {
        contexts.put(context.getConnectionId(), context);
    }

    public ConnectionContext require(String connectionId) {
        ConnectionContext context = contexts.get(connectionId);
        if (context == null) {
            throw new BizException("连接不存在或已过期");
        }
        return context;
    }

    public void remove(String connectionId) {
        ConnectionContext context = contexts.remove(connectionId);
        if (context != null && context.getDataSource() != null) {
            context.getDataSource().close();
        }
    }
}
