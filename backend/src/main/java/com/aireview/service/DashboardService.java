package com.aireview.service;

import com.aireview.dto.DashboardVO;
import java.util.List;

/** 数字大屏的数据聚合：全部只读，写操作不在此处。 */
public interface DashboardService {

    /** 顶部汇总：全站 Token / 存储 / 今日用量 / 活跃用户。 */
    DashboardVO.Overview overview();

    /**
     * 用户列表，支持按用户名/昵称筛选与按 Token、存储排序。
     *
     * @param keyword 为空则不过滤
     * @param sort    token | storage | calls，其它值按 token
     * @param order   asc | desc，默认 desc
     */
    List<DashboardVO.UserRow> users(String keyword, String sort, String order);

    /**
     * Token 消耗趋势。
     *
     * @param granularity day | week | month
     * @param range       天：最近多少天（默认 30）；周/月：最近多少个周期（默认 12）
     * @param userId      为空表示全站
     */
    DashboardVO.Trend trend(String granularity, Integer range, Long userId);

    /** 单用户详情；用户不存在时抛 404。 */
    DashboardVO.UserDetail userDetail(long userId);

    // ---- 个人视角（普通用户）：数据范围恒为当前登录用户，不接收 userId 参数 ----

    /** 我的汇总：只统计当前用户的 Token / 存储 / 今日用量。 */
    DashboardVO.Overview personalOverview();

    /** 我的趋势：只统计当前用户。 */
    DashboardVO.Trend personalTrend(String granularity, Integer range);

    /** 我的详情：场景分布与最近调用。 */
    DashboardVO.UserDetail personalDetail();
}
