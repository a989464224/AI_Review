package com.aireview.service;

import com.aireview.dto.AskMessageRequest;
import com.aireview.dto.AskQuestionRequest;
import com.aireview.dto.AskRagRequest;
import com.aireview.dto.AskResultVO;
import com.aireview.dto.ChatMessagePageVO;
import com.aireview.dto.ChatSessionVO;
import com.aireview.dto.CreateChatSessionRequest;
import com.aireview.dto.UpdateChatSessionRequest;
import java.util.List;

/** 问答会话与提问。所有登录用户均可使用，会话按 user_id 隔离。 */
public interface ChatService {

    /** 会话列表；keyword 非空时按标题或消息正文模糊搜索。 */
    List<ChatSessionVO> list(String keyword);

    ChatSessionVO create(CreateChatSessionRequest request);

    /** 改名和/或更新范围；为 null 的字段不改动。 */
    ChatSessionVO update(Long sessionId, UpdateChatSessionRequest request);

    ChatMessagePageVO messages(Long sessionId);

    void delete(Long sessionId);

    /** 统一提问入口：有范围走 RAG，无范围走普通聊天。 */
    AskResultVO ask(Long sessionId, AskMessageRequest request);

    /** 兼容旧接口：普通聊天提问。 */
    AskResultVO askChat(Long sessionId, AskQuestionRequest request);

    /** 兼容旧接口：RAG 提问。 */
    AskResultVO askRag(Long sessionId, AskRagRequest request);
}
