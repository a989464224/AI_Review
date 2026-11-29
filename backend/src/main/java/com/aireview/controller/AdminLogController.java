package com.aireview.controller;

import com.aireview.common.Result;
import com.aireview.logging.LogPage;
import com.aireview.logging.LogQueryService;
import com.aireview.security.RequireRole;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理员日志查询接口。直接读取 Logback 应用日志文件，不建表、不提供任意文件读取。
 * 仅 {@code ROLE_ADMIN} 可访问。
 */
@RestController
@RequestMapping("/api/admin/logs")
public class AdminLogController {

    private final LogQueryService logQueryService;

    public AdminLogController(LogQueryService logQueryService) {
        this.logQueryService = logQueryService;
    }

    @GetMapping
    @RequireRole("ROLE_ADMIN")
    public Result<LogPage> logs(
        @RequestParam(defaultValue = "1") int page,
        @RequestParam(defaultValue = "20") int size,
        @RequestParam(required = false) String level,
        @RequestParam(required = false) String keyword,
        @RequestParam(required = false) String traceId) {
        return Result.ok(logQueryService.query(page, size, level, keyword, traceId));
    }
}
