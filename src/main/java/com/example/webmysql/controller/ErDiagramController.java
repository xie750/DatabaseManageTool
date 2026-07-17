package com.example.webmysql.controller;

import com.example.webmysql.common.ApiResponse;
import com.example.webmysql.service.ErDiagramService;
import com.example.webmysql.vo.er.ErModelVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/connections/{connectionId}/databases/{databaseName}/er-model")
public class ErDiagramController {
    private static final Logger log = LoggerFactory.getLogger(ErDiagramController.class);

    private final ErDiagramService erDiagramService;

    public ErDiagramController(ErDiagramService erDiagramService) {
        this.erDiagramService = erDiagramService;
    }

    @GetMapping
    public ApiResponse<ErModelVO> model(@PathVariable String connectionId,
                                        @PathVariable String databaseName) {
        try {
            return ApiResponse.ok("查询成功", erDiagramService.getErModel(connectionId, databaseName));
        } catch (Exception ex) {
            log.error("ER 图模型读取失败，connectionId={}, database={}", connectionId, databaseName, ex);
            ErModelVO fallback = new ErModelVO();
            fallback.setConnectionId(connectionId);
            fallback.setDatabase(databaseName);
            return ApiResponse.ok("ER 图元数据读取失败，已返回空模型", fallback);
        }
    }
}
