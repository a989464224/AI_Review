package com.aireview.controller;

import com.aireview.common.Result;
import com.aireview.dto.AskRagRequest;
import com.aireview.dto.AskResultVO;
import com.aireview.service.ChatService;
import com.aireview.logging.OperationLog;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 知识库问答提问：请求体携带本次显式授权的资料范围。所有登录用户可用。 */
@RestController
@RequestMapping("/api/rag/sessions")
public class RagController {
    private final ChatService chatService;

    public RagController(ChatService chatService) {
        this.chatService = chatService;
    }

    @PostMapping("/{id}/messages")
    @OperationLog(module = "问答", action = "知识库问答")
    public Result<AskResultVO> askRag(@PathVariable Long id,
        @Valid @RequestBody AskRagRequest request) {
        return Result.ok(chatService.askRag(id, request));
    }
}
