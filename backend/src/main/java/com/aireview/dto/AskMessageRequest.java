package com.aireview.dto;

import jakarta.validation.constraints.NotBlank;

/** 统一提问请求：问题必填，范围可选，模型可选。无范围走普通聊天，有范围走 RAG。 */
public record AskMessageRequest(
    @NotBlank String question,
    SelectedScope selectedScope,
    String modelId) {
}
