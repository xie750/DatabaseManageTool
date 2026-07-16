package com.example.webmysql.controller;

import com.example.webmysql.common.ApiResponse;
import com.example.webmysql.dto.database.CreateDatabaseRequest;
import com.example.webmysql.dto.database.UpdateDatabaseRequest;
import com.example.webmysql.service.DatabaseService;
import com.example.webmysql.vo.DatabaseVO;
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
import java.util.Map;

@RestController
@RequestMapping("/api/connections/{connectionId}/databases")
public class DatabaseController {
    private final DatabaseService databaseService;

    public DatabaseController(DatabaseService databaseService) {
        this.databaseService = databaseService;
    }

    @GetMapping
    public ApiResponse<List<DatabaseVO>> list(@PathVariable String connectionId) {
        return ApiResponse.ok("查询成功", databaseService.listDatabases(connectionId));
    }

    @PostMapping
    public ApiResponse<Void> create(@PathVariable String connectionId,
                                    @Valid @RequestBody CreateDatabaseRequest request) {
        databaseService.createDatabase(connectionId, request);
        return ApiResponse.ok(null);
    }

    @PutMapping("/{databaseName}")
    public ApiResponse<Void> update(@PathVariable String connectionId,
                                    @PathVariable String databaseName,
                                    @Valid @RequestBody UpdateDatabaseRequest request) {
        databaseService.updateDatabase(connectionId, databaseName, request);
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/{databaseName}")
    public ApiResponse<Void> drop(@PathVariable String connectionId,
                                  @PathVariable String databaseName,
                                  @RequestParam(defaultValue = "false") boolean confirm) {
        databaseService.dropDatabase(connectionId, databaseName, confirm);
        return ApiResponse.ok(null);
    }

    @GetMapping("/{databaseName}/procedures")
    public ApiResponse<List<Map<String, Object>>> procedures(@PathVariable String connectionId,
                                                              @PathVariable String databaseName) {
        return ApiResponse.ok("查询成功", databaseService.listProcedures(connectionId, databaseName));
    }

    @GetMapping("/{databaseName}/functions")
    public ApiResponse<List<Map<String, Object>>> functions(@PathVariable String connectionId,
                                                             @PathVariable String databaseName) {
        return ApiResponse.ok("查询成功", databaseService.listFunctions(connectionId, databaseName));
    }

    @GetMapping("/{databaseName}/triggers")
    public ApiResponse<List<Map<String, Object>>> triggers(@PathVariable String connectionId,
                                                            @PathVariable String databaseName) {
        return ApiResponse.ok("查询成功", databaseService.listTriggers(connectionId, databaseName));
    }

    @GetMapping("/{databaseName}/events")
    public ApiResponse<List<Map<String, Object>>> events(@PathVariable String connectionId,
                                                          @PathVariable String databaseName) {
        return ApiResponse.ok("查询成功", databaseService.listEvents(connectionId, databaseName));
    }
}
