package com.aireview.dto;

import java.util.List;

/** 一次 RAG 问答的范围：知识库 ID 或若干本人资料，二选一。 */
public record SelectedScope(Long knowledgeBaseId, List<ScopedResource> resourceIds) {
}
