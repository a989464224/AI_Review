package com.aireview.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** RAG 提问请求：问题 + 本次显式授权的资料范围。 */
public record AskRagRequest(
    @NotBlank String question,
    @NotNull SelectedScope selectedScope
) {
}
