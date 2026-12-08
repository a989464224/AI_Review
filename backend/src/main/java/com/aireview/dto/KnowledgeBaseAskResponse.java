package com.aireview.dto;

import java.util.List;

/** 知识库问答结果：AI 回答与引用来源。 */
public record KnowledgeBaseAskResponse(
    String answer,
    List<KnowledgeBaseCitation> citations
) {
}
