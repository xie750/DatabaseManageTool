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
}
