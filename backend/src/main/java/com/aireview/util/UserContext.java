package com.aireview.util;

import com.aireview.common.BusinessException;
import com.aireview.common.ResultCode;

/**
 * 当前登录用户上下文。由 {@code JwtInterceptor} 在请求进入时写入、请求结束时清理，
 * Service 层一律从这里取用户 ID，不信任前端传入的 userId。
 */
public final class UserContext {
    private static final ThreadLocal<Long> CURRENT_USER = new ThreadLocal<>();

    /**
     * 请求结束时供请求日志过滤器读取的用户 ID 属性名。由 {@code JwtInterceptor} 在
     * {@code afterCompletion} 清理 ThreadLocal 前写入——过滤器在过滤器链尾才拿到控制权，
     * 此时 {@code UserContext} 已被清空，只能通过该 request attribute 取到本次请求的用户。
     */
    public static final String ATTRIBUTE_USER_ID = UserContext.class.getName() + ".userId";

    private UserContext() {
    }

    public static void set(Long userId) {
        CURRENT_USER.set(userId);
    }

    public static Long get() {
        return CURRENT_USER.get();
    }

    public static Long require() {
        Long userId = CURRENT_USER.get();
        if (userId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        return userId;
    }

    public static void clear() {
        CURRENT_USER.remove();
    }
}
