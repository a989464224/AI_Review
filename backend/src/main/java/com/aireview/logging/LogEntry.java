package com.aireview.logging;

/**
 * 单条日志记录。{@code raw} 为脱敏后的完整日志行，{@code message} 为解析出的消息部分；
 * 两者都经过敏感信息（密码 / Token / Authorization / Cookie 等）过滤，不会泄露敏感内容。
 */
public record LogEntry(
    String timestamp,
    String level,
    String traceId,
    String logger,
    String message,
    String raw) {
}
