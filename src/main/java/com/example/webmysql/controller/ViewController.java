package com.example.webmysql.controller;

import com.example.webmysql.common.ApiResponse;
import com.example.webmysql.dto.view.CreateViewRequest;
import com.example.webmysql.service.ViewService;
import com.example.webmysql.vo.ViewVO;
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
@RequestMapping("/api/connections/{connectionId}/databases/{databaseName}/views")
public class ViewController {
    private final ViewService viewService;

    public ViewController(ViewService viewService) {
        this.viewService = viewService;
    }

    @GetMapping
    public ApiResponse<List<ViewVO>> list(@PathVariable String connectionId,
                                          @PathVariable String databaseName) {
        return ApiResponse.ok("查询成功", viewService.listViews(connectionId, databaseName));
    }

    @PostMapping
    public ApiResponse<Void> create(@PathVariable String connectionId,
                                    @PathVariable String databaseName,
                                    @Valid @RequestBody CreateViewRequest request) {
        viewService.createView(connectionId, databaseName, request);
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/{viewName}")
    public ApiResponse<Void> drop(@PathVariable String connectionId,
                                  @PathVariable String databaseName,
                                  @PathVariable String viewName,
                                  @RequestParam(defaultValue = "false") boolean confirm) {
        viewService.dropView(connectionId, databaseName, viewName, confirm);
        return ApiResponse.ok(null);
    }
}
