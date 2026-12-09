package com.aireview.controller;

import com.aireview.common.Result;
import com.aireview.dto.DashboardVO;
import com.aireview.security.RequireRole;
import com.aireview.service.DashboardService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 数字大屏数据接口（仅管理员）。
 *
 * <p>大屏只读：Token 用量来自 {@code token_usage} 明细，存储占用由附件/文档/笔记实时汇总。
 * 前端按 {@code refreshSeconds} 轮询，因此这里不做缓存，保证「实时刷新」拿到的是最新值。
 */
@RestController
@RequestMapping("/api/admin/dashboard")
public class DashboardController {
    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    /** 顶部汇总卡片。 */
    @GetMapping("/overview")
    @RequireRole("ROLE_ADMIN")
    public Result<DashboardVO.Overview> overview() {
        return Result.ok(dashboardService.overview());
    }

    /** 用户排行 / 筛选。 */
    @GetMapping("/users")
    @RequireRole("ROLE_ADMIN")
    public Result<List<DashboardVO.UserRow>> users(
        @RequestParam(required = false) String keyword,
        @RequestParam(required = false, defaultValue = "token") String sort,
        @RequestParam(required = false, defaultValue = "desc") String order) {
        return Result.ok(dashboardService.users(keyword, sort, order));
    }

    /** Token 消耗趋势：day / week / month，可只看某个用户。 */
    @GetMapping("/trend")
    @RequireRole("ROLE_ADMIN")
    public Result<DashboardVO.Trend> trend(
        @RequestParam(required = false, defaultValue = "day") String granularity,
        @RequestParam(required = false) Integer range,
        @RequestParam(required = false) Long userId) {
        return Result.ok(dashboardService.trend(granularity, range, userId));
    }

    /** 单用户详情：额度、场景分布、最近调用。 */
    @GetMapping("/users/{id}")
    @RequireRole("ROLE_ADMIN")
    public Result<DashboardVO.UserDetail> userDetail(@PathVariable Long id) {
        return Result.ok(dashboardService.userDetail(id));
    }
}
