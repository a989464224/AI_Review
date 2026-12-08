package com.aireview.dto;

/** RAG 范围中单条资料的标识：类型 + ID。 */
public record ScopedResource(String resourceType, Long resourceId) {
}
