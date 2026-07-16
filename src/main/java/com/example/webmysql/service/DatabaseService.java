package com.example.webmysql.service;

import com.example.webmysql.dto.database.CreateDatabaseRequest;
import com.example.webmysql.dto.database.CreateFunctionRequest;
import com.example.webmysql.dto.database.UpdateDatabaseRequest;
import com.example.webmysql.vo.DatabaseVO;

import java.util.List;
import java.util.Map;

public interface DatabaseService {
    List<DatabaseVO> listDatabases(String connectionId);

    void createDatabase(String connectionId, CreateDatabaseRequest request);

    void updateDatabase(String connectionId, String databaseName, UpdateDatabaseRequest request);

    void dropDatabase(String connectionId, String databaseName, boolean confirm);

    List<Map<String, Object>> listProcedures(String connectionId, String databaseName);

    List<Map<String, Object>> listFunctions(String connectionId, String databaseName);

    void createFunction(String connectionId, String databaseName, CreateFunctionRequest request);

    void dropFunction(String connectionId, String databaseName, String functionName, boolean confirm);

    List<Map<String, Object>> listTriggers(String connectionId, String databaseName);

    List<Map<String, Object>> listEvents(String connectionId, String databaseName);
}
