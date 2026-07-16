package com.example.webmysql.service;

import com.example.webmysql.dto.index.CreateIndexRequest;
import com.example.webmysql.vo.IndexVO;

import java.util.List;

public interface IndexService {
    List<IndexVO> listIndexes(String connectionId, String databaseName, String tableName);

    void createIndex(String connectionId, String databaseName, String tableName, CreateIndexRequest request);

    void dropIndex(String connectionId, String databaseName, String tableName, String indexName, boolean confirm);
}
