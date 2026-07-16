package com.example.webmysql.service;

import com.example.webmysql.dto.sql.CreateSavedQueryRequest;
import com.example.webmysql.dto.sql.UpdateSavedQueryRequest;
import com.example.webmysql.vo.SavedQueryVO;

import java.util.List;

public interface SavedQueryService {
    List<SavedQueryVO> list(String connectionId, String databaseName);

    SavedQueryVO create(String connectionId, String databaseName, CreateSavedQueryRequest request);

    SavedQueryVO update(String connectionId, String databaseName, Long queryId, UpdateSavedQueryRequest request);

    void delete(String connectionId, String databaseName, Long queryId);
}
