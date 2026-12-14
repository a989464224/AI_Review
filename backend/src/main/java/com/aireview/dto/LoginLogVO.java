package com.aireview.dto;

import java.time.LocalDateTime;

/** 登录日志列表项。 */
public record LoginLogVO(
    Long id,
    String username,
    String loginType,
    Boolean success,
    String clientIp,
    String userAgent,
    String message,
    LocalDateTime createdAt
) {
}
