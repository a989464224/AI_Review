package com.aireview.service;

import com.aireview.dto.KnowledgeBaseAskRequest;
import com.aireview.dto.KnowledgeBaseAskResponse;

/** 知识库问答（RAG）：基于知识库内已索引资料检索并生成回答。 */
public interface KnowledgeBaseAskService {
    KnowledgeBaseAskResponse ask(Long knowledgeBaseId, KnowledgeBaseAskRequest request);
}
