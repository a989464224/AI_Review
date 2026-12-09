package com.aireview.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 知识库问答请求。 */
public record KnowledgeBaseAskRequest(
    @NotBlank(message = "问题不能为空")
    @Size(max = 2000, message = "问题不能超过 2000 个字符")
    String question,
    String modelId
) {
    public KnowledgeBaseAskRequest(String question) {
        this(question, null);
    }
}
