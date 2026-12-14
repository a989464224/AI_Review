package com.aireview.controller;

import com.aireview.common.PageResult;
import com.aireview.common.Result;
import com.aireview.dto.LoginLogVO;
import com.aireview.dto.OperationLogVO;
import com.aireview.logging.LogPage;
import com.aireview.logging.LogQueryService;
import com.aireview.security.RequireRole;
import com.aireview.service.LoginLogService;
import com.aireview.service.OperationLogService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理员日志中心接口，三类日志各有独立来源：
 *
 * <ul>
 *   <li>{@code GET /api/admin/logs}：运行日志，直接读 Logback 文件，不建表、不接受任意路径；</li>
 *   <li>{@code GET /api/admin/logs/logins}：登录日志，读 {@code sys_login_log}；</li>
 *   <li>{@code GET /api/admin/logs/operations}：操作日志，读 {@code sys_operation_log}。</li>
 * </ul>
 *
 * 仅 {@code ROLE_ADMIN} 可访问。
 */
@RestController
@RequestMapping("/api/admin/logs")
public class AdminLogController {

    private final LogQueryService logQueryService;
    private final LoginLogService loginLogService;
    private final OperationLogService operationLogService;

    public AdminLogController(LogQueryService logQueryService, LoginLogService loginLogService,
        OperationLogService operationLogService) {
        this.logQueryService = logQueryService;
        this.loginLogService = loginLogService;
        this.operationLogService = operationLogService;
    }

    /** 运行日志：按级别、关键字与 traceId 筛选。 */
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

    /** 登录日志：按用户名、登录方式、成功与否筛选。 */
    @GetMapping("/logins")
    @RequireRole("ROLE_ADMIN")
    public Result<PageResult<LoginLogVO>> logins(
        @RequestParam(defaultValue = "1") int page,
        @RequestParam(defaultValue = "20") int size,
        @RequestParam(required = false) String username,
        @RequestParam(required = false) String loginType,
        @RequestParam(required = false) Boolean success,
        @RequestParam(required = false) String keyword) {
        return Result.ok(loginLogService.page(page, size, username, loginType, success, keyword));
    }

    /** 操作日志：按模块、操作人、成功与否筛选。 */
    @GetMapping("/operations")
    @RequireRole("ROLE_ADMIN")
    public Result<PageResult<OperationLogVO>> operations(
        @RequestParam(defaultValue = "1") int page,
        @RequestParam(defaultValue = "20") int size,
        @RequestParam(required = false) String module,
        @RequestParam(required = false) String username,
        @RequestParam(required = false) Boolean success,
        @RequestParam(required = false) String keyword) {
        return Result.ok(operationLogService.page(page, size, module, username, success, keyword));
    }
}
