package com.example.webmysql.service;

import com.example.webmysql.dto.table.CreateTableRequest;
import com.example.webmysql.dto.table.UpdateTableRequest;
import com.example.webmysql.vo.TableDetailVO;
import com.example.webmysql.vo.TableVO;

import java.util.List;

public interface TableService {
    List<TableVO> listTables(String connectionId, String databaseName);

    TableDetailVO getTable(String connectionId, String databaseName, String tableName);

    void createTable(String connectionId, String databaseName, CreateTableRequest request);

    void updateTable(String connectionId, String databaseName, String tableName, UpdateTableRequest request);

    void dropTable(String connectionId, String databaseName, String tableName, boolean confirm);
}
