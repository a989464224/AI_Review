package com.aireview.dto;

import java.util.List;

/** 会话消息页：消息 + 当时保存的 RAG 范围快照。 */
public record ChatMessagePageVO(List<ChatMessageVO> messages, SelectedScope selectedScope) {
}
