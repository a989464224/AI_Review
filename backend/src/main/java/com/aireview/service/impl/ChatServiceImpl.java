package com.aireview.service.impl;

import com.aireview.common.BusinessException;
import com.aireview.common.ResultCode;
import com.aireview.dto.AskMessageRequest;
import com.aireview.dto.AskQuestionRequest;
import com.aireview.dto.AskRagRequest;
import com.aireview.dto.AskResultVO;
import com.aireview.dto.UpdateChatSessionRequest;
import com.aireview.dto.ChatCitation;
import com.aireview.dto.ChatMessagePageVO;
import com.aireview.dto.ChatMessageVO;
import com.aireview.dto.ChatSessionVO;
import com.aireview.dto.CreateChatSessionRequest;
import com.aireview.dto.KnowledgeBaseAskResponse;
import com.aireview.dto.KnowledgeBaseCitation;
import com.aireview.dto.ScopedResource;
import com.aireview.dto.SelectedScope;
import com.aireview.entity.ChatMessage;
import com.aireview.entity.ChatSession;
import com.aireview.entity.Document;
import com.aireview.entity.Note;
import com.aireview.index.IndexingException;
import com.aireview.index.ModelClientProvider;
import com.aireview.index.ResourceType;
import com.aireview.index.VectorHit;
import com.aireview.index.VectorSearchFilter;
import com.aireview.index.VectorStore;
import com.aireview.mapper.ChatMessageMapper;
import com.aireview.mapper.ChatSessionMapper;
import com.aireview.mapper.DocumentMapper;
import com.aireview.mapper.NoteMapper;
import com.aireview.service.ChatService;
import com.aireview.service.KnowledgeBaseAskService;
import com.aireview.util.UserContext;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 问答会话与提问实现。所有登录用户可用，数据按 user_id 隔离。 */
@Service
public class ChatServiceImpl implements ChatService {
    private static final Logger log = LoggerFactory.getLogger(ChatServiceImpl.class);

    private static final String MODE_CHAT = "chat";
    private static final String MODE_RAG = "rag";
    private static final String ROLE_USER = "user";
    private static final String ROLE_ASSISTANT = "assistant";
    private static final String INDEXED = "INDEXED";
    private static final int SNIPPET_MAX = 200;
    private static final String SYSTEM_PROMPT =
        "你是知识库问答助手。请仅依据下面给出的资料片段回答用户问题，"
            + "不要编造资料中不存在的信息；如果资料不足以回答，请明确说明“资料中未找到相关信息”。"
            + "回答应简洁、准确，使用中文。";

    private final ChatSessionMapper sessionMapper;
    private final ChatMessageMapper messageMapper;
    private final NoteMapper noteMapper;
    private final DocumentMapper documentMapper;
    private final VectorStore vectorStore;
    private final ModelClientProvider modelClientProvider;
    private final KnowledgeBaseAskService knowledgeBaseAskService;
    private final ObjectMapper objectMapper;
    private final int topKPerResource;
    private final int topK;

    public ChatServiceImpl(ChatSessionMapper sessionMapper, ChatMessageMapper messageMapper,
        NoteMapper noteMapper, DocumentMapper documentMapper, @Lazy VectorStore vectorStore,
        ModelClientProvider modelClientProvider, KnowledgeBaseAskService knowledgeBaseAskService,
        ObjectMapper objectMapper,
        @Value("${ai-review.ask.top-k-per-resource:3}") int topKPerResource,
        @Value("${ai-review.ask.top-k:5}") int topK) {
        this.sessionMapper = sessionMapper;
        this.messageMapper = messageMapper;
        this.noteMapper = noteMapper;
        this.documentMapper = documentMapper;
        this.vectorStore = vectorStore;
        this.modelClientProvider = modelClientProvider;
        this.knowledgeBaseAskService = knowledgeBaseAskService;
        this.objectMapper = objectMapper;
        this.topKPerResource = Math.max(1, topKPerResource);
        this.topK = Math.max(1, topK);
    }

    @Override
    public List<ChatSessionVO> list(String keyword) {
        Long userId = UserContext.require();
        var query = Wrappers.<ChatSession>lambdaQuery().eq(ChatSession::getUserId, userId);
        if (keyword != null && !keyword.isBlank()) {
            String kw = keyword.trim();
            // 命中标题，或命中该会话下任一消息正文
            List<Long> matched = messageMapper.selectList(
                Wrappers.<ChatMessage>lambdaQuery()
                    .like(ChatMessage::getContent, kw)
                    .select(ChatMessage::getSessionId))
                .stream().map(ChatMessage::getSessionId).distinct().toList();
            query.and(w -> w.like(ChatSession::getTitle, kw)
                .or(!matched.isEmpty(), i -> i.in(ChatSession::getId, matched)));
        }
        query.orderByDesc(ChatSession::getUpdatedAt);
        return sessionMapper.selectList(query).stream().map(this::toSessionVO).toList();
    }

    @Override
    public ChatSessionVO create(CreateChatSessionRequest request) {
        Long userId = UserContext.require();
        // 复用已有的空会话：没有任何消息的会话直接返回，避免反复新建堆积
        List<ChatSession> sessions = sessionMapper.selectList(
            Wrappers.<ChatSession>lambdaQuery()
                .eq(ChatSession::getUserId, userId)
                .orderByDesc(ChatSession::getUpdatedAt));
        if (!sessions.isEmpty()) {
            List<Long> ids = sessions.stream().map(ChatSession::getId).toList();
            List<Long> nonEmpty = messageMapper.selectList(
                Wrappers.<ChatMessage>lambdaQuery()
                    .in(ChatMessage::getSessionId, ids)
                    .select(ChatMessage::getSessionId))
                .stream().map(ChatMessage::getSessionId).distinct().toList();
            ChatSession empty = sessions.stream()
                .filter(session -> !nonEmpty.contains(session.getId()))
                .findFirst().orElse(null);
            if (empty != null) {
                return toSessionVO(empty);
            }
        }
        ChatSession session = new ChatSession();
        session.setUserId(userId);
        // 会话类型不再区分，统一存 chat；mode 仅作兼容保留
        session.setMode(MODE_CHAT);
        session.setTitle(request.title() == null || request.title().isBlank() ? "新会话" : request.title().trim());
        sessionMapper.insert(session);
        return toSessionVO(sessionMapper.selectById(session.getId()));
    }

    @Override
    public ChatSessionVO update(Long sessionId, UpdateChatSessionRequest request) {
        ChatSession session = loadSession(sessionId);
        boolean changed = false;
        if (request.title() != null && !request.title().isBlank()) {
            session.setTitle(request.title().trim());
            changed = true;
        }
        if (request.selectedScope() != null) {
            session.setSelectedScope(toJson(request.selectedScope()));
            changed = true;
        }
        if (changed) {
            sessionMapper.updateById(session);
        }
        return toSessionVO(sessionMapper.selectById(sessionId));
    }

    @Override
    public ChatMessagePageVO messages(Long sessionId) {
        ChatSession session = loadSession(sessionId);
        List<ChatMessageVO> messages = messageMapper.selectList(
            Wrappers.<ChatMessage>lambdaQuery()
                .eq(ChatMessage::getSessionId, sessionId)
                .orderByAsc(ChatMessage::getId)).stream()
            .map(this::toMessageVO)
            .toList();
        return new ChatMessagePageVO(messages, parseScope(session.getSelectedScope()));
    }

    @Override
    @Transactional
    public void delete(Long sessionId) {
        loadSession(sessionId);
        messageMapper.delete(Wrappers.<ChatMessage>lambdaQuery().eq(ChatMessage::getSessionId, sessionId));
        sessionMapper.deleteById(sessionId);
    }

    @Override
    @Transactional
    public AskResultVO ask(Long sessionId, AskMessageRequest request) {
        SelectedScope scope = request.selectedScope();
        boolean hasScope = scope != null && scope.knowledgeBaseId() != null
            || scope != null && scope.resourceIds() != null && !scope.resourceIds().isEmpty();
        if (hasScope) {
            return doAskRag(sessionId, request.question().trim(), scope);
        }
        return doAskChat(sessionId, request.question().trim());
    }

    @Override
    @Transactional
    public AskResultVO askChat(Long sessionId, AskQuestionRequest request) {
        return doAskChat(sessionId, request.question().trim());
    }

    @Override
    @Transactional
    public AskResultVO askRag(Long sessionId, AskRagRequest request) {
        return doAskRag(sessionId, request.question().trim(), request.selectedScope());
    }

    private AskResultVO doAskChat(Long sessionId, String question) {
        loadSession(sessionId);
        ChatMessage userMessage = insertMessage(sessionId, ROLE_USER, question, null);
        String answer;
        try {
            answer = modelClientProvider.chat(question, ModelClientProvider.SCENE_CHAT);
        } catch (IndexingException exception) {
            log.warn("普通聊天模型调用失败: {}", exception.getMessage());
            throw new BusinessException(ResultCode.UPSTREAM_UNAVAILABLE,
                exception.isConfigurationError() ? exception.getMessage() : "AI 服务暂时不可用，请稍后重试");
        }
        ChatMessage assistantMessage = insertMessage(sessionId, ROLE_ASSISTANT, answer, null);
        return new AskResultVO(toMessageVO(userMessage), toMessageVO(assistantMessage));
    }

    private AskResultVO doAskRag(Long sessionId, String question, SelectedScope scope) {
        ChatSession session = loadSession(sessionId);
        ChatMessage userMessage = insertMessage(sessionId, ROLE_USER, question, null);

        RagAnswer result;
        try {
            result = answerRag(scope, question);
        } catch (BusinessException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            log.warn("RAG 检索失败: {}", exception.getMessage());
            throw new BusinessException(ResultCode.UPSTREAM_UNAVAILABLE, "检索服务暂时不可用，请稍后重试");
        }

        // 保存本次范围快照，供回看时还原
        session.setSelectedScope(toJson(scope));
        sessionMapper.updateById(session);

        String citationsJson = result.citations().isEmpty() ? null : toJson(result.citations());
        ChatMessage assistantMessage = insertMessage(sessionId, ROLE_ASSISTANT, result.answer(), citationsJson);
        return new AskResultVO(toMessageVO(userMessage), toMessageVO(assistantMessage));
    }

    /** 按范围生成回答：knowledgeBaseId 走知识库问答；resourceIds 走指定资料检索。 */
    private RagAnswer answerRag(SelectedScope scope, String question) {
        if (scope == null || (scope.knowledgeBaseId() == null
            && (scope.resourceIds() == null || scope.resourceIds().isEmpty()))) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "请选择知识库或资料");
        }
        if (scope.knowledgeBaseId() != null) {
            KnowledgeBaseAskResponse response = knowledgeBaseAskService.ask(scope.knowledgeBaseId(),
                new com.aireview.dto.KnowledgeBaseAskRequest(question));
            List<ChatCitation> citations = response.citations() == null ? List.of()
                : response.citations().stream().map(this::toChatCitation).toList();
            return new RagAnswer(response.answer(), citations);
        }
        return answerByResources(scope.resourceIds(), question);
    }

    /** 指定本人资料范围：加载资料 → 嵌入问题 → 向量检索 → 生成回答。 */
    private RagAnswer answerByResources(List<ScopedResource> resources, String question) {
        Long userId = UserContext.require();
        List<Long> noteIds = new ArrayList<>();
        List<Long> documentIds = new ArrayList<>();
        for (ScopedResource resource : resources) {
            if (resource == null || resource.resourceId() == null || resource.resourceType() == null) {
                continue;
            }
            if (ResourceType.NOTE.name().equals(resource.resourceType())) {
                noteIds.add(resource.resourceId());
            } else if (ResourceType.DOCUMENT.name().equals(resource.resourceType())) {
                documentIds.add(resource.resourceId());
            }
        }
        if (noteIds.isEmpty() && documentIds.isEmpty()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "请选择有效的资料");
        }

        // 只允许检索「本人」的资料：跨用户的 resourceId 会被过滤掉，避免借此读到别人的笔记
        Map<Long, Note> notes = noteIds.isEmpty() ? Map.of() : noteMapper.selectList(
                Wrappers.<Note>lambdaQuery()
                    .in(Note::getId, noteIds)
                    .eq(Note::getUserId, userId)).stream()
            .collect(Collectors.toMap(Note::getId, Function.identity()));
        Map<Long, Document> documents = documentIds.isEmpty() ? Map.of() : documentMapper.selectList(
                Wrappers.<Document>lambdaQuery()
                    .in(Document::getId, documentIds)
                    .eq(Document::getUserId, userId)).stream()
            .collect(Collectors.toMap(Document::getId, Function.identity()));

        record Target(ResourceType type, long id, String name, int version, long ownerId) {}
        List<Target> targets = new ArrayList<>();
        for (ScopedResource resource : resources) {
            if (resource == null || resource.resourceId() == null || resource.resourceType() == null) {
                continue;
            }
            if (ResourceType.NOTE.name().equals(resource.resourceType())) {
                Note note = notes.get(resource.resourceId());
                if (note == null || !INDEXED.equals(note.getIndexStatus())) {
                    continue;
                }
                targets.add(new Target(ResourceType.NOTE, note.getId(), displayName(note.getTitle()),
                    version(note.getContentVersion()), nvl(note.getUserId())));
            } else if (ResourceType.DOCUMENT.name().equals(resource.resourceType())) {
                Document document = documents.get(resource.resourceId());
                if (document == null || !INDEXED.equals(document.getIndexStatus())) {
                    continue;
                }
                targets.add(new Target(ResourceType.DOCUMENT, document.getId(), displayName(document.getFileName()),
                    version(document.getContentVersion()), nvl(document.getUserId())));
            }
        }
        if (targets.isEmpty()) {
            // 覆盖三种情况：资料不存在、不属于当前用户（已被过滤）、尚未索引完成
            throw new BusinessException(ResultCode.BAD_REQUEST,
                "所选资料不可用（可能不存在、不属于你或尚未完成索引）");
        }

        float[] queryVector;
        try {
            List<float[]> vectors = modelClientProvider.embed(List.of(question));
            if (vectors.isEmpty()) {
                throw new IndexingException("嵌入模型返回空结果");
            }
            queryVector = vectors.get(0);
        } catch (IndexingException exception) {
            log.warn("问题嵌入失败: {}", exception.getMessage());
            throw new BusinessException(ResultCode.UPSTREAM_UNAVAILABLE,
                exception.isConfigurationError() ? exception.getMessage() : "AI 服务暂时不可用，请稍后重试");
        }

        record Hit(Target target, VectorHit hit) {}
        List<Hit> hits = new ArrayList<>();
        for (Target target : targets) {
            // 只允许检索本人资料，避免通过范围参数越权读取他人切片
            if (target.ownerId() != userId) {
                continue;
            }
            for (VectorHit hit : vectorStore.search(
                new VectorSearchFilter(target.ownerId(), target.type(), target.id(),
                    target.version(), topKPerResource), queryVector)) {
                hits.add(new Hit(target, hit));
            }
        }
        hits.sort(Comparator.comparingDouble((Hit h) -> h.hit().score()).reversed());
        List<Hit> top = hits.stream().limit(topK).toList();
        if (top.isEmpty()) {
            return new RagAnswer("资料中未找到与问题相关的信息。", List.of());
        }

        StringBuilder context = new StringBuilder();
        List<ChatCitation> citations = new ArrayList<>();
        for (int i = 0; i < top.size(); i++) {
            Hit item = top.get(i);
            context.append('[').append(i + 1).append("] 《").append(item.target().name()).append("》\n")
                .append(item.hit().content()).append('\n');
            citations.add(new ChatCitation(i + 1, String.valueOf(item.hit().chunkId()),
                item.target().type().name(), item.target().id(), item.target().name(),
                snippet(item.hit().content())));
        }
        String userContent = "以下是资料中的相关内容片段：\n\n" + context
            + "\n用户问题：" + question + "\n\n请依据上述资料回答。";
        String answer;
        try {
            answer = modelClientProvider.chatWithSystem(SYSTEM_PROMPT, userContent,
                ModelClientProvider.SCENE_RAG);
        } catch (IndexingException exception) {
            log.warn("文本模型调用失败: {}", exception.getMessage());
            throw new BusinessException(ResultCode.UPSTREAM_UNAVAILABLE,
                exception.isConfigurationError() ? exception.getMessage() : "AI 服务暂时不可用，请稍后重试");
        }
        return new RagAnswer(answer, citations);
    }

    private ChatMessage insertMessage(Long sessionId, String role, String content, String citations) {
        ChatMessage message = new ChatMessage();
        message.setSessionId(sessionId);
        message.setRole(role);
        message.setContent(content);
        message.setCitations(citations);
        messageMapper.insert(message);
        return messageMapper.selectById(message.getId());
    }

    private ChatSession loadSession(Long sessionId) {
        Long userId = UserContext.require();
        ChatSession session = sessionMapper.selectOne(Wrappers.<ChatSession>lambdaQuery()
            .eq(ChatSession::getId, sessionId).eq(ChatSession::getUserId, userId));
        if (session == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        return session;
    }

    private ChatSessionVO toSessionVO(ChatSession session) {
        return new ChatSessionVO(session.getId(), session.getMode(), session.getTitle(),
            session.getCreatedAt(), session.getUpdatedAt());
    }

    private ChatMessageVO toMessageVO(ChatMessage message) {
        return new ChatMessageVO(message.getId(), message.getRole(), message.getContent(),
            message.getCreatedAt(), parseCitations(message.getCitations()));
    }

    private ChatCitation toChatCitation(KnowledgeBaseCitation citation) {
        return new ChatCitation(0, "", citation.resourceType(), citation.resourceId(),
            citation.resourceName(), citation.snippet());
    }

    private SelectedScope parseScope(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(json, SelectedScope.class);
        } catch (JsonProcessingException exception) {
            log.warn("解析范围快照失败: {}", exception.getMessage());
            return null;
        }
    }

    private List<ChatCitation> parseCitations(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return List.of(objectMapper.readValue(json, ChatCitation[].class));
        } catch (JsonProcessingException exception) {
            log.warn("解析引用快照失败: {}", exception.getMessage());
            return List.of();
        }
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new BusinessException(ResultCode.INTERNAL_ERROR, "数据序列化失败");
        }
    }

    private static int version(Integer value) {
        return value == null ? 0 : value;
    }

    private static long nvl(Long value) {
        return value == null ? 0L : value;
    }

    private static String displayName(String name) {
        return name == null || name.isBlank() ? "未命名资料" : name;
    }

    private static String snippet(String content) {
        if (content == null) {
            return "";
        }
        String text = content.replace('\n', ' ').trim();
        return text.length() <= SNIPPET_MAX ? text : text.substring(0, SNIPPET_MAX) + "…";
    }

    private record RagAnswer(String answer, List<ChatCitation> citations) {}
}
