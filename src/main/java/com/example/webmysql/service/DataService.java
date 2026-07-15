package com.example.webmysql.service;

import com.example.webmysql.common.PageResult;
import com.example.webmysql.dto.data.RowCreateRequest;
import com.example.webmysql.dto.data.RowDeleteRequest;
import com.example.webmysql.dto.data.RowUpdateRequest;

import java.util.Map;

public interface DataService {
    PageResult<Map<String, Object>> pageRows(String connectionId, String databaseName, String tableName, int page, int pageSize);

    void insertRow(String connectionId, String databaseName, String tableName, RowCreateRequest request);

    void updateRow(String connectionId, String databaseName, String tableName, RowUpdateRequest request);

    void deleteRow(String connectionId, String databaseName, String tableName, RowDeleteRequest request);
}
