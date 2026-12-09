package com.aireview.dto;

/** 提问成功后回传的本轮 user / assistant 两条消息，以及可能已更新标题的会话。 */
public record AskResultVO(ChatMessageVO userMessage, ChatMessageVO assistantMessage,
                          ChatSessionVO session) {
}
