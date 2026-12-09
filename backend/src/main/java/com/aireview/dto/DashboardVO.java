package com.aireview.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 数字大屏 DTO 集合。
 *
 * <p>额度口径：每个用户各自拥有 {@code tokenQuota} / {@code storageQuota}，
 * 全站总额度 = 单人额度 × 用户数；剩余额度不足时前端标红。
 */
public final class DashboardVO {

    private DashboardVO() {
    }

    /** 顶部汇总卡片。 */
    public record Overview(
        int userCount,
        long tokenUsed,
        long tokenQuota,
        long tokenRemaining,
        long storageUsed,
        long storageQuota,
        long storageRemaining,
        long todayTokens,
        long todayCalls,
        int activeUsers,
        long totalCalls,
        LocalDateTime updatedAt) {
    }

    /** 用户维度的一行：Token 与存储用量相对各自额度。 */
    public record UserRow(
        long userId,
        String username,
        String nickname,
        long tokenUsed,
        long tokenQuota,
        long tokenRemaining,
        double tokenPercent,
        long storageUsed,
        long storageQuota,
        long storageRemaining,
        double storagePercent,
        long callCount,
        LocalDateTime lastActiveAt) {
    }

    /** 趋势图：按天/周/月的时间序列，缺口已补 0。 */
    public record Trend(
        String granularity,
        List<Point> points,
        long totalTokens,
        long totalCalls) {

        public record Point(String label, long tokens, long calls) {
        }
    }

    /** 单用户详情：场景分布 + 最近调用。 */
    public record UserDetail(
        UserRow user,
        List<Scene> scenes,
        List<Call> recent) {

        public record Scene(String scene, long tokens, long calls) {
        }

        public record Call(String scene, String model, int tokens, LocalDateTime createdAt) {
        }
    }
}
