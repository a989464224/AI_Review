package com.aireview.dto;

import java.time.LocalDateTime;

/** 操作日志列表项。参数已经脱敏并截断，可直接展示。 */
public record OperationLogVO(
    Long id,
    Long userId,
    String username,
    String module,
    String action,
    String httpMethod,
    String uri,
    String params,
    Boolean success,
    Integer statusCode,
    String errorMessage,
    String clientIp,
    String userAgent,
    Long durationMs,
    String traceId,
    LocalDateTime createdAt
) {
}
