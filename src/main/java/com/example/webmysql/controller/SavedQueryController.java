package com.example.webmysql.controller;

import com.example.webmysql.common.ApiResponse;
import com.example.webmysql.dto.sql.CreateSavedQueryRequest;
import com.example.webmysql.dto.sql.UpdateSavedQueryRequest;
import com.example.webmysql.service.SavedQueryService;
import com.example.webmysql.vo.SavedQueryVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/connections/{connectionId}/databases/{databaseName}/saved-queries")
public class SavedQueryController {
    private final SavedQueryService savedQueryService;

    public SavedQueryController(SavedQueryService savedQueryService) {
        this.savedQueryService = savedQueryService;
    }

    @GetMapping
    public ApiResponse<List<SavedQueryVO>> list(@PathVariable String connectionId,
                                                @PathVariable String databaseName) {
        return ApiResponse.ok("查询成功", savedQueryService.list(connectionId, databaseName));
    }

    @PostMapping
    public ApiResponse<SavedQueryVO> create(@PathVariable String connectionId,
                                            @PathVariable String databaseName,
                                            @Valid @RequestBody CreateSavedQueryRequest request) {
        return ApiResponse.ok("保存成功", savedQueryService.create(connectionId, databaseName, request));
    }

    @PutMapping("/{queryId}")
    public ApiResponse<SavedQueryVO> update(@PathVariable String connectionId,
                                            @PathVariable String databaseName,
                                            @PathVariable Long queryId,
                                            @Valid @RequestBody UpdateSavedQueryRequest request) {
        return ApiResponse.ok("保存成功", savedQueryService.update(connectionId, databaseName, queryId, request));
    }

    @DeleteMapping("/{queryId}")
    public ApiResponse<Void> delete(@PathVariable String connectionId,
                                    @PathVariable String databaseName,
                                    @PathVariable Long queryId) {
        savedQueryService.delete(connectionId, databaseName, queryId);
        return ApiResponse.ok("删除成功", null);
    }
}
