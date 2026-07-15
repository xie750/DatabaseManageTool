package com.example.webmysql.controller;

import com.example.webmysql.common.ApiResponse;
import com.example.webmysql.dto.connection.ConnectionRequest;
import com.example.webmysql.service.ConnectionService;
import com.example.webmysql.vo.ConnectionVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/connections")
public class ConnectionController {
    private final ConnectionService connectionService;

    public ConnectionController(ConnectionService connectionService) {
        this.connectionService = connectionService;
    }

    @PostMapping("/test")
    public ApiResponse<Boolean> test(@Valid @RequestBody ConnectionRequest request) {
        return ApiResponse.ok("连接成功", connectionService.test(request));
    }

    @PostMapping
    public ApiResponse<ConnectionVO> create(@Valid @RequestBody ConnectionRequest request) {
        return ApiResponse.ok("连接成功", connectionService.create(request));
    }

    @DeleteMapping("/{connectionId}")
    public ApiResponse<Void> close(@PathVariable String connectionId) {
        connectionService.close(connectionId);
        return ApiResponse.ok(null);
    }
}
