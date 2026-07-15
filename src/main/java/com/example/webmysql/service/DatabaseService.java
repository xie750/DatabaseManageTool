package com.example.webmysql.service;

import com.example.webmysql.dto.database.CreateDatabaseRequest;
import com.example.webmysql.dto.database.UpdateDatabaseRequest;
import com.example.webmysql.vo.DatabaseVO;

import java.util.List;

public interface DatabaseService {
    List<DatabaseVO> listDatabases(String connectionId);

    void createDatabase(String connectionId, CreateDatabaseRequest request);

    void updateDatabase(String connectionId, String databaseName, UpdateDatabaseRequest request);

    void dropDatabase(String connectionId, String databaseName, boolean confirm);
}
