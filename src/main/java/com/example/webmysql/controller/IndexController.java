package com.example.webmysql.controller;

import com.example.webmysql.common.ApiResponse;
import com.example.webmysql.dto.index.CreateIndexRequest;
import com.example.webmysql.service.IndexService;
import com.example.webmysql.vo.IndexVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/connections/{connectionId}/databases/{databaseName}/tables/{tableName}/indexes")
public class IndexController {
    private final IndexService indexService;

    public IndexController(IndexService indexService) {
        this.indexService = indexService;
    }

    @GetMapping
    public ApiResponse<List<IndexVO>> list(@PathVariable String connectionId,
                                           @PathVariable String databaseName,
                                           @PathVariable String tableName) {
        return ApiResponse.ok("查询成功", indexService.listIndexes(connectionId, databaseName, tableName));
    }

    @PostMapping
    public ApiResponse<Void> create(@PathVariable String connectionId,
                                    @PathVariable String databaseName,
                                    @PathVariable String tableName,
                                    @Valid @RequestBody CreateIndexRequest request) {
        indexService.createIndex(connectionId, databaseName, tableName, request);
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/{indexName}")
    public ApiResponse<Void> drop(@PathVariable String connectionId,
                                  @PathVariable String databaseName,
                                  @PathVariable String tableName,
                                  @PathVariable String indexName,
                                  @RequestParam(defaultValue = "false") boolean confirm) {
        indexService.dropIndex(connectionId, databaseName, tableName, indexName, confirm);
        return ApiResponse.ok(null);
    }
}
