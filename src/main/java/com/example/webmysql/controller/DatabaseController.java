package com.example.webmysql.controller;

import com.example.webmysql.common.ApiResponse;
import com.example.webmysql.dto.database.CreateDatabaseRequest;
import com.example.webmysql.dto.database.CreateFunctionRequest;
import com.example.webmysql.dto.database.UpdateDatabaseRequest;
import com.example.webmysql.service.DatabaseExportFile;
import com.example.webmysql.service.DatabaseExportService;
import com.example.webmysql.service.DatabaseService;
import com.example.webmysql.vo.DatabaseVO;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/connections/{connectionId}/databases")
public class DatabaseController {
    private final DatabaseService databaseService;
    private final DatabaseExportService databaseExportService;

    public DatabaseController(DatabaseService databaseService,
                              DatabaseExportService databaseExportService) {
        this.databaseService = databaseService;
        this.databaseExportService = databaseExportService;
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

    @GetMapping("/{databaseName}/export")
    public ResponseEntity<StreamingResponseBody> export(@PathVariable String connectionId,
                                                        @PathVariable String databaseName) {
        DatabaseExportFile exportFile = databaseExportService.prepareExport(connectionId, databaseName);
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(exportFile.getFilename(), StandardCharsets.UTF_8)
                .build();
        StreamingResponseBody body = outputStream -> databaseExportService.writeExport(exportFile, outputStream);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(MediaType.parseMediaType("application/sql; charset=UTF-8"))
                .body(body);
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

    @PostMapping("/{databaseName}/functions")
    public ApiResponse<Void> createFunction(@PathVariable String connectionId,
                                            @PathVariable String databaseName,
                                            @RequestBody CreateFunctionRequest request) {
        databaseService.createFunction(connectionId, databaseName, request);
        return ApiResponse.ok("函数保存成功", null);
    }

    @DeleteMapping("/{databaseName}/functions/{functionName}")
    public ApiResponse<Void> dropFunction(@PathVariable String connectionId,
                                          @PathVariable String databaseName,
                                          @PathVariable String functionName,
                                          @RequestParam(defaultValue = "false") boolean confirm) {
        databaseService.dropFunction(connectionId, databaseName, functionName, confirm);
        return ApiResponse.ok(null);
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
