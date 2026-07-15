package com.example.webmysql.controller;

import com.example.webmysql.common.ApiResponse;
import com.example.webmysql.common.PageResult;
import com.example.webmysql.dto.data.RowCreateRequest;
import com.example.webmysql.dto.data.RowDeleteRequest;
import com.example.webmysql.dto.data.RowUpdateRequest;
import com.example.webmysql.service.DataService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/connections/{connectionId}/databases/{databaseName}/tables/{tableName}/rows")
public class DataController {
    private final DataService dataService;

    public DataController(DataService dataService) {
        this.dataService = dataService;
    }

    @GetMapping
    public ApiResponse<PageResult<Map<String, Object>>> page(@PathVariable String connectionId,
                                                             @PathVariable String databaseName,
                                                             @PathVariable String tableName,
                                                             @RequestParam(defaultValue = "1") int page,
                                                             @RequestParam(defaultValue = "20") int pageSize) {
        return ApiResponse.ok("查询成功", dataService.pageRows(connectionId, databaseName, tableName, page, pageSize));
    }

    @PostMapping
    public ApiResponse<Void> insert(@PathVariable String connectionId,
                                    @PathVariable String databaseName,
                                    @PathVariable String tableName,
                                    @RequestBody RowCreateRequest request) {
        dataService.insertRow(connectionId, databaseName, tableName, request);
        return ApiResponse.ok(null);
    }

    @PutMapping
    public ApiResponse<Void> update(@PathVariable String connectionId,
                                    @PathVariable String databaseName,
                                    @PathVariable String tableName,
                                    @RequestBody RowUpdateRequest request) {
        dataService.updateRow(connectionId, databaseName, tableName, request);
        return ApiResponse.ok(null);
    }

    @DeleteMapping
    public ApiResponse<Void> delete(@PathVariable String connectionId,
                                    @PathVariable String databaseName,
                                    @PathVariable String tableName,
                                    @RequestBody RowDeleteRequest request) {
        dataService.deleteRow(connectionId, databaseName, tableName, request);
        return ApiResponse.ok(null);
    }
}
