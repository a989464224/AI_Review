package com.aireview.cache;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.time.Duration;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * 大屏数据缓存：请求先读 Redis，未命中再回源 MySQL 并把结果写回。
 *
 * <p>设计要点：
 * <ul>
 *   <li><b>版本号失效</b>：key 里带一个全局版本号，Token 记账后对版本号自增，
 *       旧版本 key 自然失效且由 TTL 回收，避免 SCAN/DEL 这类全量扫描；</li>
 *   <li><b>Redis 不可用不影响功能</b>：任何 Redis 异常都退化为直接查库，只记日志；</li>
 *   <li><b>TTL 兜底</b>：缓存默认 15 秒过期，即使漏了主动失效也不会长期读到旧数据。</li>
 * </ul>
 *
 * <p>注意：这里刻意使用独立的 {@link ObjectMapper}，不用容器里那个——全局 mapper 把
 * LocalDateTime 序列化成 {@code yyyy-MM-dd HH:mm:ss}，而反序列化只认 ISO 格式，
 * 直接复用会导致「写得进、读不出」，缓存永远不命中。
 */
@Component
public class DashboardCache {
    private static final Logger log = LoggerFactory.getLogger(DashboardCache.class);
    private static final String PREFIX = "dashboard:v1";
    private static final String VERSION_KEY = PREFIX + ":version";

    /** 统一 ISO-8601 时间格式，保证写入与读回一致。 */
    private static final ObjectMapper MAPPER = JsonMapper.builder()
        .addModule(new JavaTimeModule())
        .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
        .build();

    private final StringRedisTemplate redis;
    private final Duration ttl;

    public DashboardCache(StringRedisTemplate redis,
        @Value("${ai-review.dashboard.cache-ttl-seconds:15}") long ttlSeconds) {
        this.redis = redis;
        this.ttl = Duration.ofSeconds(Math.max(ttlSeconds, 1));
    }

    /**
     * 读缓存；未命中或 Redis 异常时执行 {@code loader} 回源，并尽力写回缓存。
     */
    public <T> T getOrLoad(String suffix, TypeReference<T> type, Supplier<T> loader) {
        String key = key(suffix);
        if (key != null) {
            try {
                String cached = redis.opsForValue().get(key);
                if (cached != null) {
                    return MAPPER.readValue(cached, type);
                }
            } catch (Exception exception) {
                log.warn("大屏缓存读取失败，回源数据库 key={}: {}", key, exception.getMessage());
            }
        }

        T value = loader.get();

        if (key != null) {
            try {
                redis.opsForValue().set(key, MAPPER.writeValueAsString(value), ttl);
            } catch (Exception exception) {
                log.warn("大屏缓存写入失败 key={}: {}", key, exception.getMessage());
            }
        }
        return value;
    }

    /** Token 记账后调用：版本号自增，所有旧缓存立即失效。 */
    public void invalidate() {
        try {
            redis.opsForValue().increment(VERSION_KEY);
        } catch (Exception exception) {
            log.warn("大屏缓存失效失败: {}", exception.getMessage());
        }
    }

    /** Redis 不可用时返回 null，调用方跳过缓存直接查库。 */
    private String key(String suffix) {
        try {
            String version = redis.opsForValue().get(VERSION_KEY);
            return PREFIX + ":" + (version == null ? "0" : version) + ":" + suffix;
        } catch (Exception exception) {
            log.warn("大屏缓存版本号读取失败，本次跳过缓存: {}", exception.getMessage());
            return null;
        }
    }
}
