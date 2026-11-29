package com.aireview.logging;

import java.util.List;

/** 日志分页结果。按时间倒序（最新的在前）。 */
public record LogPage(List<LogEntry> items, int page, int size, long total, boolean hasMore) {
    public static LogPage empty(int page, int size) {
        return new LogPage(List.of(), page, size, 0, false);
    }
}
