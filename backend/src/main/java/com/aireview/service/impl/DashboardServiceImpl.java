package com.aireview.service.impl;

import com.aireview.cache.DashboardCache;
import com.aireview.common.BusinessException;
import com.aireview.common.ResultCode;
import com.aireview.dto.DashboardSceneRow;
import com.aireview.dto.DashboardStorageRow;
import com.aireview.dto.DashboardTrendRow;
import com.aireview.dto.DashboardUserUsageRow;
import com.aireview.dto.DashboardVO;
import com.aireview.entity.TokenUsage;
import com.aireview.entity.User;
import com.aireview.mapper.DashboardMapper;
import com.aireview.mapper.TokenUsageMapper;
import com.aireview.mapper.UserMapper;
import com.aireview.service.DashboardService;
import com.aireview.util.UserContext;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.core.type.TypeReference;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.ToLongFunction;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** 数字大屏聚合实现：所有额度按「单人额度 × 人数」计算，缺口补 0 保证折线连续。 */
@Service
public class DashboardServiceImpl implements DashboardService {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("yyyy-MM");

    private final UserMapper userMapper;
    private final TokenUsageMapper tokenUsageMapper;
    private final DashboardMapper dashboardMapper;
    private final DashboardCache dashboardCache;
    private final long tokenQuotaPerUser;
    private final long storageQuotaBytes;

    public DashboardServiceImpl(UserMapper userMapper, TokenUsageMapper tokenUsageMapper,
        DashboardMapper dashboardMapper, DashboardCache dashboardCache,
        @Value("${ai-review.dashboard.token-quota-per-user:2000000}") long tokenQuotaPerUser,
        @Value("${ai-review.dashboard.storage-quota-bytes:209715200}") long storageQuotaBytes) {
        this.userMapper = userMapper;
        this.tokenUsageMapper = tokenUsageMapper;
        this.dashboardMapper = dashboardMapper;
        this.dashboardCache = dashboardCache;
        this.tokenQuotaPerUser = Math.max(tokenQuotaPerUser, 1);
        this.storageQuotaBytes = Math.max(storageQuotaBytes, 1);
    }

    @Override
    public DashboardVO.Overview overview() {
        // 先走 Redis，未命中再查库并回填（见 DashboardCache）
        return dashboardCache.getOrLoad("overview", new TypeReference<DashboardVO.Overview>() {
        }, this::computeOverview);
    }

    private DashboardVO.Overview computeOverview() {
        List<User> users = userMapper.selectList(null);
        Map<Long, DashboardUserUsageRow> tokens = tokenMap(dashboardMapper, null);
        Map<Long, DashboardStorageRow> storage = storageMap(dashboardMapper);
        Map<Long, DashboardUserUsageRow> today = tokenMap(dashboardMapper, LocalDate.now().atStartOfDay());

        long tokenUsed = tokens.values().stream().mapToLong(DashboardUserUsageRow::getTokens).sum();
        long totalCalls = tokens.values().stream().mapToLong(DashboardUserUsageRow::getCalls).sum();
        long storageUsed = storage.values().stream().mapToLong(DashboardStorageRow::getBytes).sum();
        long todayTokens = today.values().stream().mapToLong(DashboardUserUsageRow::getTokens).sum();
        long todayCalls = today.values().stream().mapToLong(DashboardUserUsageRow::getCalls).sum();
        int activeUsers = (int) tokens.values().stream().filter(row -> row.getTokens() > 0).count();

        long tokenQuota = tokenQuotaPerUser * users.size();
        long storageQuota = storageQuotaBytes * users.size();
        return new DashboardVO.Overview(users.size(), tokenUsed, tokenQuota,
            Math.max(tokenQuota - tokenUsed, 0), storageUsed, storageQuota,
            Math.max(storageQuota - storageUsed, 0), todayTokens, todayCalls, activeUsers, totalCalls,
            LocalDateTime.now());
    }

    @Override
    public List<DashboardVO.UserRow> users(String keyword, String sort, String order) {
        String suffix = "users:" + (keyword == null ? "" : keyword) + ":" + sort + ":" + order;
        return dashboardCache.getOrLoad(suffix, new TypeReference<List<DashboardVO.UserRow>>() {
        }, () -> computeUsers(keyword, sort, order));
    }

    private List<DashboardVO.UserRow> computeUsers(String keyword, String sort, String order) {
        List<User> users = userMapper.selectList(null);
        Map<Long, DashboardUserUsageRow> tokens = tokenMap(dashboardMapper, null);
        Map<Long, DashboardStorageRow> storage = storageMap(dashboardMapper);

        String needle = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        List<DashboardVO.UserRow> rows = new ArrayList<>(users.size());
        for (User user : users) {
            if (!needle.isEmpty() && !matches(user, needle)) {
                continue;
            }
            rows.add(toRow(user, tokens.get(user.getId()), storage.get(user.getId())));
        }

        ToLongFunction<DashboardVO.UserRow> key = switch (sort == null ? "" : sort) {
            case "storage" -> DashboardVO.UserRow::storageUsed;
            case "calls" -> DashboardVO.UserRow::callCount;
            default -> DashboardVO.UserRow::tokenUsed;
        };
        Comparator<DashboardVO.UserRow> comparator = Comparator.comparingLong(key);
        rows.sort("asc".equalsIgnoreCase(order) ? comparator : comparator.reversed());
        return rows;
    }

    @Override
    public DashboardVO.Trend trend(String granularity, Integer range, Long userId) {
        String suffix = "trend:" + normalizeGranularity(granularity) + ":" + range + ":"
            + (userId == null ? "all" : userId);
        return dashboardCache.getOrLoad(suffix, new TypeReference<DashboardVO.Trend>() {
        }, () -> computeTrend(granularity, range, userId));
    }

    private DashboardVO.Trend computeTrend(String granularity, Integer range, Long userId) {
        String unit = normalizeGranularity(granularity);
        int size = normalizeRange(unit, range);
        List<String> labels = new ArrayList<>(size);
        LocalDateTime from;

        if ("week".equals(unit)) {
            LocalDate monday = LocalDate.now().with(DayOfWeek.MONDAY);
            for (int i = size - 1; i >= 0; i--) {
                labels.add(monday.minusWeeks(i).format(DAY));
            }
            from = monday.minusWeeks(size - 1L).atStartOfDay();
        } else if ("month".equals(unit)) {
            YearMonth current = YearMonth.now();
            for (int i = size - 1; i >= 0; i--) {
                labels.add(current.minusMonths(i).format(MONTH));
            }
            from = current.minusMonths(size - 1L).atDay(1).atStartOfDay();
        } else {
            LocalDate today = LocalDate.now();
            for (int i = size - 1; i >= 0; i--) {
                labels.add(today.minusDays(i).format(DAY));
            }
            from = today.minusDays(size - 1L).atStartOfDay();
        }

        List<DashboardTrendRow> raw = switch (unit) {
            case "week" -> dashboardMapper.trendByWeek(from, userId);
            case "month" -> dashboardMapper.trendByMonth(from, userId);
            default -> dashboardMapper.trendByDay(from, userId);
        };
        Map<String, DashboardTrendRow> byBucket = new HashMap<>();
        for (DashboardTrendRow row : raw) {
            byBucket.put(row.getBucket(), row);
        }

        List<DashboardVO.Trend.Point> points = new ArrayList<>(labels.size());
        long totalTokens = 0;
        long totalCalls = 0;
        for (String label : labels) {
            DashboardTrendRow row = byBucket.get(label);
            long tokensValue = row == null || row.getTokens() == null ? 0 : row.getTokens();
            long callsValue = row == null || row.getCalls() == null ? 0 : row.getCalls();
            totalTokens += tokensValue;
            totalCalls += callsValue;
            points.add(new DashboardVO.Trend.Point(label, tokensValue, callsValue));
        }
        return new DashboardVO.Trend(unit, points, totalTokens, totalCalls);
    }

    @Override
    public DashboardVO.UserDetail userDetail(long userId) {
        return dashboardCache.getOrLoad("detail:" + userId,
            new TypeReference<DashboardVO.UserDetail>() {
            }, () -> computeUserDetail(userId));
    }

    private DashboardVO.UserDetail computeUserDetail(long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        Map<Long, DashboardUserUsageRow> tokens = tokenMap(dashboardMapper, null);
        Map<Long, DashboardStorageRow> storage = storageMap(dashboardMapper);
        DashboardVO.UserRow row = toRow(user, tokens.get(userId), storage.get(userId));

        List<DashboardVO.UserDetail.Scene> scenes = dashboardMapper.sceneBreakdown(userId).stream()
            .map(scene -> new DashboardVO.UserDetail.Scene(scene.getScene(),
                scene.getTokens() == null ? 0 : scene.getTokens(),
                scene.getCalls() == null ? 0 : scene.getCalls()))
            .toList();

        List<DashboardVO.UserDetail.Call> recent = tokenUsageMapper.selectList(
                Wrappers.<TokenUsage>lambdaQuery()
                    .eq(TokenUsage::getUserId, userId)
                    .orderByDesc(TokenUsage::getCreatedAt)
                    .last("LIMIT 10"))
            .stream()
            .map(usage -> new DashboardVO.UserDetail.Call(usage.getScene(), usage.getModel(),
                usage.getTotalTokens() == null ? 0 : usage.getTotalTokens(), usage.getCreatedAt()))
            .toList();

        return new DashboardVO.UserDetail(row, scenes, recent);
    }

    // ---- 个人视角 ----

    @Override
    public DashboardVO.Overview personalOverview() {
        long userId = UserContext.require();
        return dashboardCache.getOrLoad("me:overview:" + userId,
            new TypeReference<DashboardVO.Overview>() {
            }, () -> computePersonalOverview(userId));
    }

    private DashboardVO.Overview computePersonalOverview(long userId) {
        Map<Long, DashboardUserUsageRow> tokens = tokenMap(dashboardMapper, null);
        Map<Long, DashboardUserUsageRow> today = tokenMap(dashboardMapper, LocalDate.now().atStartOfDay());
        Map<Long, DashboardStorageRow> storage = storageMap(dashboardMapper);

        DashboardUserUsageRow mine = tokens.get(userId);
        DashboardUserUsageRow todayMine = today.get(userId);
        DashboardStorageRow storageMine = storage.get(userId);
        long tokenUsed = mine == null ? 0 : mine.getTokens();
        long calls = mine == null ? 0 : mine.getCalls();
        long todayTokens = todayMine == null ? 0 : todayMine.getTokens();
        long todayCalls = todayMine == null ? 0 : todayMine.getCalls();
        long storageUsed = storageMine == null ? 0 : storageMine.getBytes();

        // 个人视角下「用户数」恒为 1，前端据此不展示全站字段
        return new DashboardVO.Overview(1, tokenUsed, tokenQuotaPerUser,
            Math.max(tokenQuotaPerUser - tokenUsed, 0), storageUsed, storageQuotaBytes,
            Math.max(storageQuotaBytes - storageUsed, 0), todayTokens, todayCalls,
            tokenUsed > 0 ? 1 : 0, calls, LocalDateTime.now());
    }

    @Override
    public DashboardVO.Trend personalTrend(String granularity, Integer range) {
        // 强制限定为当前用户：个人接口不接收 userId，避免越权查看他人趋势
        return trend(granularity, range, UserContext.require());
    }

    @Override
    public DashboardVO.UserDetail personalDetail() {
        return userDetail(UserContext.require());
    }

    // ---- 内部工具 ----

    private Map<Long, DashboardUserUsageRow> tokenMap(DashboardMapper mapper, LocalDateTime from) {
        Map<Long, DashboardUserUsageRow> map = new HashMap<>();
        for (DashboardUserUsageRow row : mapper.sumTokensByUser(from)) {
            row.setTokens(row.getTokens() == null ? 0 : row.getTokens());
            row.setCalls(row.getCalls() == null ? 0 : row.getCalls());
            map.put(row.getUserId(), row);
        }
        return map;
    }

    private Map<Long, DashboardStorageRow> storageMap(DashboardMapper mapper) {
        Map<Long, DashboardStorageRow> map = new HashMap<>();
        for (DashboardStorageRow row : mapper.sumStorageByUser()) {
            row.setBytes(row.getBytes() == null ? 0 : row.getBytes());
            map.put(row.getUserId(), row);
        }
        return map;
    }

    private DashboardVO.UserRow toRow(User user, DashboardUserUsageRow usage, DashboardStorageRow storage) {
        long tokenUsed = usage == null || usage.getTokens() == null ? 0 : usage.getTokens();
        long calls = usage == null || usage.getCalls() == null ? 0 : usage.getCalls();
        long storageUsed = storage == null || storage.getBytes() == null ? 0 : storage.getBytes();
        return new DashboardVO.UserRow(user.getId(), user.getUsername(), user.getNickname(),
            tokenUsed, tokenQuotaPerUser, Math.max(tokenQuotaPerUser - tokenUsed, 0),
            percent(tokenUsed, tokenQuotaPerUser),
            storageUsed, storageQuotaBytes, Math.max(storageQuotaBytes - storageUsed, 0),
            percent(storageUsed, storageQuotaBytes),
            calls, usage == null ? null : usage.getLastActiveAt());
    }

    private static double percent(long used, long quota) {
        if (quota <= 0) {
            return 0;
        }
        return Math.min(used * 100.0 / quota, 100.0);
    }

    private static boolean matches(User user, String needle) {
        return contains(user.getUsername(), needle) || contains(user.getNickname(), needle);
    }

    private static boolean contains(String value, String needle) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(needle);
    }

    private static String normalizeGranularity(String granularity) {
        String unit = granularity == null ? "day" : granularity.trim().toLowerCase(Locale.ROOT);
        return switch (unit) {
            case "week", "month" -> unit;
            default -> "day";
        };
    }

    private static int normalizeRange(String unit, Integer range) {
        int fallback = "day".equals(unit) ? 30 : 12;
        int max = "day".equals(unit) ? 90 : 36;
        if (Objects.isNull(range)) {
            return fallback;
        }
        return Math.min(Math.max(range, 1), max);
    }
}
