package com.example.webmysql.service;

import com.example.webmysql.dto.sql.SqlExecuteRequest;
import com.example.webmysql.dto.sql.SqlExecuteResponse;
import com.example.webmysql.vo.SqlHistoryVO;

import java.util.List;

public interface SqlService {
    SqlExecuteResponse execute(String connectionId, SqlExecuteRequest request);

    List<SqlHistoryVO> history(String connectionId);

    void clearHistory(String connectionId);
}
