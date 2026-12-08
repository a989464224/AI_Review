package com.aireview.dto;

import java.time.LocalDateTime;
import java.util.List;

/** 消息，对齐前端 ChatMessage。 */
public record ChatMessageVO(
    Long id,
    String role,
    String content,
    LocalDateTime createdAt,
    List<ChatCitation> citations
) {
}
