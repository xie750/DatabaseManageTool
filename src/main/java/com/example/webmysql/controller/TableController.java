package com.example.webmysql.controller;

import com.example.webmysql.common.ApiResponse;
import com.example.webmysql.dto.table.CreateTableRequest;
import com.example.webmysql.dto.table.UpdateTableRequest;
import com.example.webmysql.service.TableService;
import com.example.webmysql.vo.TableDetailVO;
import com.example.webmysql.vo.TableVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/connections/{connectionId}/databases/{databaseName}/tables")
public class TableController {
    private final TableService tableService;

    public TableController(TableService tableService) {
        this.tableService = tableService;
    }

    @GetMapping
    public ApiResponse<List<TableVO>> list(@PathVariable String connectionId,
                                           @PathVariable String databaseName) {
        return ApiResponse.ok("查询成功", tableService.listTables(connectionId, databaseName));
    }

    @GetMapping("/{tableName}")
    public ApiResponse<TableDetailVO> detail(@PathVariable String connectionId,
                                             @PathVariable String databaseName,
                                             @PathVariable String tableName) {
        return ApiResponse.ok("查询成功", tableService.getTable(connectionId, databaseName, tableName));
    }

    @PostMapping
    public ApiResponse<Void> create(@PathVariable String connectionId,
                                    @PathVariable String databaseName,
                                    @Valid @RequestBody CreateTableRequest request) {
        tableService.createTable(connectionId, databaseName, request);
        return ApiResponse.ok(null);
    }

    @PutMapping("/{tableName}")
    public ApiResponse<Void> update(@PathVariable String connectionId,
                                    @PathVariable String databaseName,
                                    @PathVariable String tableName,
                                    @RequestBody UpdateTableRequest request) {
        tableService.updateTable(connectionId, databaseName, tableName, request);
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/{tableName}")
    public ApiResponse<Void> drop(@PathVariable String connectionId,
                                  @PathVariable String databaseName,
                                  @PathVariable String tableName,
                                  @RequestParam(defaultValue = "false") boolean confirm) {
        tableService.dropTable(connectionId, databaseName, tableName, confirm);
        return ApiResponse.ok(null);
    }
}
