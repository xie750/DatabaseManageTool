package com.example.webmysql.service;

import com.example.webmysql.dto.view.CreateViewRequest;
import com.example.webmysql.vo.ViewVO;

import java.util.List;

public interface ViewService {
    List<ViewVO> listViews(String connectionId, String databaseName);

    void createView(String connectionId, String databaseName, CreateViewRequest request);

    void dropView(String connectionId, String databaseName, String viewName, boolean confirm);
}
