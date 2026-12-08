package com.aireview.dto;

import jakarta.validation.constraints.NotBlank;

/** 提问请求（普通聊天/RAG 共用问题字段）。 */
public record AskQuestionRequest(@NotBlank String question) {
}
