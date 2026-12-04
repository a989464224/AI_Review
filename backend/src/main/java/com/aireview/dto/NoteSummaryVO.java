package com.aireview.dto;

import java.time.LocalDateTime;

/**
 * 列表项，不含正文，避免一页拉回大量 Markdown。
 * {@code highlight} 仅在关键词搜索命中时携带匹配片段（已转义，仅含 {@code <mark>} 标签），普通列表为 null。
 */
public record NoteSummaryVO(
    Long id,
    String title,
    Boolean isPinned,
    Boolean isArchived,
    String indexStatus,
    String indexError,
    LocalDateTime createdAt,
    LocalDateTime updatedAt,
    String highlight
) {
}
