package com.aireview.controller;

import com.aireview.common.Result;
import com.aireview.dto.DashboardVO;
import com.aireview.service.DashboardService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 个人资源大屏（任意登录用户可用）。
 *
 * <p>与 {@code /api/admin/dashboard} 的区别：这里所有接口的数据范围恒为当前登录用户，
 * 不接受 userId 参数，也不提供用户列表/排行，避免普通用户看到他人用量。
 */
@RestController
@RequestMapping("/api/dashboard")
public class MyDashboardController {
    private final DashboardService dashboardService;

    public MyDashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    /** 我的汇总：Token / 存储 / 今日用量。 */
    @GetMapping("/overview")
    public Result<DashboardVO.Overview> overview() {
        return Result.ok(dashboardService.personalOverview());
    }

    /** 我的 Token 趋势：日 / 周 / 月，范围恒为本人。 */
    @GetMapping("/trend")
    public Result<DashboardVO.Trend> trend(
        @RequestParam(required = false, defaultValue = "day") String granularity,
        @RequestParam(required = false) Integer range) {
        return Result.ok(dashboardService.personalTrend(granularity, range));
    }

    /** 我的详情：场景分布 + 最近调用。 */
    @GetMapping("/detail")
    public Result<DashboardVO.UserDetail> detail() {
        return Result.ok(dashboardService.personalDetail());
    }
}
