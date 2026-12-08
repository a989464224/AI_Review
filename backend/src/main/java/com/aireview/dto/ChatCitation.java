package com.aireview.dto;

/** 问答消息引用的切片来源（回看时从快照还原）。 */
public record ChatCitation(
    int ordinal,
    String chunkId,
    String resourceType,
    Long resourceId,
    String resourceName,
    String contentSnapshot
) {
}
