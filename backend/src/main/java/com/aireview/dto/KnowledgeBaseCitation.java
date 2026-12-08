package com.aireview.dto;

/** 问答引用来源：命中切片所属的资料及片段预览。 */
public record KnowledgeBaseCitation(
    String resourceType,
    Long resourceId,
    String resourceName,
    String snippet
) {
}
