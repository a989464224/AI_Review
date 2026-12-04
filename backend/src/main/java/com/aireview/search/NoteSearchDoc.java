package com.aireview.search;

/**
 * ES 文档。{@code updatedAt} 用 ISO-8601 字符串（{@code T} 分隔），
 * 因为 Spring 全局日期格式是空格分隔，ES 的 date 类型无法解析。
 */
public record NoteSearchDoc(long noteId, long userId, String title, String content,
    boolean isPinned, boolean isArchived, long searchVersion, boolean deleted, String updatedAt) { }
