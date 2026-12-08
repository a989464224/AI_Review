package com.aireview.dto;

/** 提问成功后回传的本轮 user / assistant 两条消息。 */
public record AskResultVO(ChatMessageVO userMessage, ChatMessageVO assistantMessage) {
}
