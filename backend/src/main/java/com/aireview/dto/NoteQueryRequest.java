package com.aireview.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/** 列表查询条件；keyword 非空时走 Elasticsearch 全文搜索，否则走 MySQL 分页。 */
public record NoteQueryRequest(
    Boolean isPinned,

    Boolean isArchived,

    @Min(value = 1, message = "页码从 1 开始")
    Integer page,

    @Min(value = 1, message = "每页至少 1 条")
    @Max(value = 100, message = "每页最多 100 条")
    Integer size,

    @Size(max = 200, message = "关键词最长 200 字")
    String keyword
) {
    public long pageOrDefault() {
        return page == null ? 1L : page;
    }

    public long sizeOrDefault() {
        return size == null ? 20L : size;
    }
}
