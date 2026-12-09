package com.aireview.dto;

/**
 * 知识库资料正文（成员可见）：用于详情页点击资料预览内容。
 *
 * <p>与 {@code /api/notes/{id}} 不同，这里走「知识库成员」鉴权，
 * 因此共享库里的 VIEWER 也能看到他人资料的正文。
 */
public record KnowledgeBaseResourceContentVO(
    String resourceType,
    Long resourceId,
    String title,
    String content,
    String indexStatus,
    boolean truncated) {
}
