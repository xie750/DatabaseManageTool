package com.example.webmysql.service.impl;

import com.example.webmysql.vo.SqlHistoryVO;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

@Component
public class SqlHistoryStore {
    private static final int MAX_HISTORY_PER_CONNECTION = 100;

    private final AtomicLong idGenerator = new AtomicLong(1);
    private final Map<String, Deque<SqlHistoryVO>> histories = new HashMap<>();

    public synchronized void insert(SqlHistoryVO history) {
        history.setId(idGenerator.getAndIncrement());
        Deque<SqlHistoryVO> connectionHistory = histories.computeIfAbsent(
                history.getConnectionId(),
                ignored -> new ArrayDeque<>()
        );
        connectionHistory.addFirst(history);
        while (connectionHistory.size() > MAX_HISTORY_PER_CONNECTION) {
            connectionHistory.removeLast();
        }
    }

    public synchronized List<SqlHistoryVO> findByConnectionId(String connectionId) {
        Deque<SqlHistoryVO> connectionHistory = histories.get(connectionId);
        if (connectionHistory == null) {
            return List.of();
        }
        return new ArrayList<>(connectionHistory);
    }

    public synchronized void deleteByConnectionId(String connectionId) {
        histories.remove(connectionId);
    }
}
