package com.aireview.service.impl;

import com.aireview.cache.DashboardCache;
import com.aireview.entity.TokenUsage;
import com.aireview.mapper.TokenUsageMapper;
import com.aireview.util.UserContext;
import java.time.LocalDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Token 用量记账：模型调用成功后落一条明细，供数字大屏聚合。
 *
 * <p>统计属于旁路能力，任何异常都只记日志，绝不影响业务主流程；
 * 异步线程（如资料索引）没有用户上下文，不计入个人账。
 */
@Component
public class TokenUsageRecorder {
    private static final Logger log = LoggerFactory.getLogger(TokenUsageRecorder.class);

    private final TokenUsageMapper tokenUsageMapper;
    private final DashboardCache dashboardCache;

    public TokenUsageRecorder(TokenUsageMapper tokenUsageMapper, DashboardCache dashboardCache) {
        this.tokenUsageMapper = tokenUsageMapper;
        this.dashboardCache = dashboardCache;
    }

    public void record(String scene, String model, int promptTokens, int completionTokens) {
        Long userId = UserContext.get();
        if (userId == null) {
            return;
        }
        int prompt = Math.max(promptTokens, 0);
        int completion = Math.max(completionTokens, 0);
        int total = prompt + completion;
        if (total <= 0) {
            return;
        }
        try {
            TokenUsage usage = new TokenUsage();
            usage.setUserId(userId);
            usage.setScene(scene);
            usage.setModel(model == null ? "" : model);
            usage.setPromptTokens(prompt);
            usage.setCompletionTokens(completion);
            usage.setTotalTokens(total);
            usage.setSource("REAL");
            usage.setCreatedAt(LocalDateTime.now());
            tokenUsageMapper.insert(usage);
            // 新用量落库后让大屏缓存立即失效，保证刷新就能看到最新数字
            dashboardCache.invalidate();
        } catch (RuntimeException exception) {
            log.warn("Token 用量记账失败 scene={} userId={}: {}", scene, userId, exception.getMessage());
        }
    }
}
