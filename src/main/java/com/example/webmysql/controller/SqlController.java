package com.example.webmysql.controller;

import com.example.webmysql.common.ApiResponse;
import com.example.webmysql.dto.sql.SqlExecuteRequest;
import com.example.webmysql.dto.sql.SqlExecuteResponse;
import com.example.webmysql.service.SqlService;
import com.example.webmysql.vo.SqlHistoryVO;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/connections/{connectionId}/sql")
public class SqlController {

    private final SqlService sqlService;

    public SqlController(SqlService sqlService) {
        this.sqlService = sqlService;
    }

    @PostMapping("/execute")
    public ApiResponse<SqlExecuteResponse> execute(
            @PathVariable String connectionId,
            @RequestBody SqlExecuteRequest request) {
        return ApiResponse.ok("查询完成", sqlService.execute(connectionId, request));
    }

    @GetMapping("/history")
    public ApiResponse<List<SqlHistoryVO>> history(@PathVariable String connectionId) {
        return ApiResponse.ok(sqlService.history(connectionId));
    }

    @DeleteMapping("/history")
    public ApiResponse<Void> clearHistory(@PathVariable String connectionId) {
        sqlService.clearHistory(connectionId);
        return ApiResponse.ok("历史记录已清除", null);
    }
}
