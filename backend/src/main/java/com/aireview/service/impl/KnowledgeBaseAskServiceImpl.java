package com.aireview.service.impl;

import com.aireview.common.BusinessException;
import com.aireview.common.ResultCode;
import com.aireview.dto.KnowledgeBaseAskRequest;
import com.aireview.dto.KnowledgeBaseAskResponse;
import com.aireview.dto.KnowledgeBaseCitation;
import com.aireview.dto.KnowledgeBaseResourceVO;
import com.aireview.entity.Document;
import com.aireview.entity.Note;
import com.aireview.index.IndexingException;
import com.aireview.index.ModelClientProvider;
import com.aireview.index.ResourceType;
import com.aireview.index.VectorHit;
import com.aireview.index.VectorSearchFilter;
import com.aireview.index.VectorStore;
import com.aireview.mapper.DocumentMapper;
import com.aireview.mapper.NoteMapper;
import com.aireview.service.KnowledgeBaseAskService;
import com.aireview.service.KnowledgeBaseService;
import com.aireview.util.UserContext;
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

/**
 * 知识库问答（RAG）：问题嵌入 → 在该知识库已索引的笔记/文件切片中做向量检索 →
 * 拼提示词调用文本模型生成回答，并返回引用来源。
 */
@Service
public class KnowledgeBaseAskServiceImpl implements KnowledgeBaseAskService {
    private static final Logger log = LoggerFactory.getLogger(KnowledgeBaseAskServiceImpl.class);

    private static final String INDEXED = "INDEXED";
    private static final int SNIPPET_MAX = 200;

    private static final String SYSTEM_PROMPT =
        "你是知识库问答助手。请仅依据下面给出的资料片段回答用户问题，"
            + "不要编造资料中不存在的信息；如果资料不足以回答，请明确说明“资料中未找到相关信息”。"
            + "回答应简洁、准确，使用中文。";

    private final KnowledgeBaseService knowledgeBaseService;
    private final NoteMapper noteMapper;
    private final DocumentMapper documentMapper;
    private final VectorStore vectorStore;
    private final ModelClientProvider modelClientProvider;
    private final int topKPerResource;
    private final int topK;

    public KnowledgeBaseAskServiceImpl(KnowledgeBaseService knowledgeBaseService,
        NoteMapper noteMapper, DocumentMapper documentMapper, @Lazy VectorStore vectorStore,
        ModelClientProvider modelClientProvider,
        @Value("${ai-review.ask.top-k-per-resource:3}") int topKPerResource,
        @Value("${ai-review.ask.top-k:5}") int topK) {
        this.knowledgeBaseService = knowledgeBaseService;
        this.noteMapper = noteMapper;
        this.documentMapper = documentMapper;
        this.vectorStore = vectorStore;
        this.modelClientProvider = modelClientProvider;
        this.topKPerResource = Math.max(1, topKPerResource);
        this.topK = Math.max(1, topK);
    }

    @Override
    public KnowledgeBaseAskResponse ask(Long knowledgeBaseId, KnowledgeBaseAskRequest request) {
        Long userId = UserContext.require();
        // listResources 内部做成员校验（非成员 403），并返回带 indexStatus 与名称的资源列表
        List<KnowledgeBaseResourceVO> resources = knowledgeBaseService.listResources(knowledgeBaseId);
        List<IndexedResource> indexed = collectIndexed(resources);
        if (indexed.isEmpty()) {
            throw new BusinessException(ResultCode.BAD_REQUEST,
                "知识库中还没有已索引的资料，请先关联笔记或文件并等待索引完成");
        }

        float[] queryVector = embedQuestion(request.question());

        List<RetrievedChunk> chunks;
        try {
            chunks = retrieve(userId, indexed, queryVector);
        } catch (RuntimeException exception) {
            log.warn("向量检索失败: {}", exception.getMessage());
            throw new BusinessException(ResultCode.UPSTREAM_UNAVAILABLE, "检索服务暂时不可用，请稍后重试");
        }
        if (chunks.isEmpty()) {
            return new KnowledgeBaseAskResponse("知识库资料中未找到与问题相关的信息。", List.of());
        }

        String answer = generate(chunks, request.question());
        List<KnowledgeBaseCitation> citations = chunks.stream()
            .map(chunk -> new KnowledgeBaseCitation(
                chunk.resource().type().name(), chunk.resource().id(), chunk.resource().name(),
                snippet(chunk.hit().content())))
            .toList();
        return new KnowledgeBaseAskResponse(answer, citations);
    }

    private List<IndexedResource> collectIndexed(List<KnowledgeBaseResourceVO> resources) {
        List<Long> noteIds = new ArrayList<>();
        List<Long> documentIds = new ArrayList<>();
        for (KnowledgeBaseResourceVO resource : resources) {
            if (!INDEXED.equals(resource.indexStatus())) {
                continue;
            }
            if (ResourceType.NOTE.name().equals(resource.resourceType())) {
                noteIds.add(resource.resourceId());
            } else if (ResourceType.DOCUMENT.name().equals(resource.resourceType())) {
                documentIds.add(resource.resourceId());
            }
        }

        Map<Long, Note> notes = noteIds.isEmpty() ? Map.of() : noteMapper.selectBatchIds(noteIds).stream()
            .collect(Collectors.toMap(Note::getId, Function.identity()));
        Map<Long, Document> documents = documentIds.isEmpty() ? Map.of() : documentMapper.selectBatchIds(documentIds).stream()
            .collect(Collectors.toMap(Document::getId, Function.identity()));

        List<IndexedResource> result = new ArrayList<>();
        for (KnowledgeBaseResourceVO resource : resources) {
            if (!INDEXED.equals(resource.indexStatus())) {
                continue;
            }
            int contentVersion;
            if (ResourceType.NOTE.name().equals(resource.resourceType())) {
                Note note = notes.get(resource.resourceId());
                if (note == null) {
                    continue;
                }
                contentVersion = version(note.getContentVersion());
            } else if (ResourceType.DOCUMENT.name().equals(resource.resourceType())) {
                Document document = documents.get(resource.resourceId());
                if (document == null) {
                    continue;
                }
                contentVersion = version(document.getContentVersion());
            } else {
                continue;
            }
            result.add(new IndexedResource(ResourceType.valueOf(resource.resourceType()),
                resource.resourceId(), displayName(resource.name()), contentVersion));
        }
        return result;
    }

    private float[] embedQuestion(String question) {
        try {
            List<float[]> vectors = modelClientProvider.embed(List.of(question));
            if (vectors.isEmpty()) {
                throw new IndexingException("嵌入模型返回空结果");
            }
            return vectors.get(0);
        } catch (IndexingException exception) {
            log.warn("问题嵌入失败: {}", exception.getMessage());
            throw new BusinessException(ResultCode.UPSTREAM_UNAVAILABLE, "AI 服务暂时不可用，请稍后重试");
        }
    }

    private List<RetrievedChunk> retrieve(Long userId, List<IndexedResource> indexed, float[] queryVector) {
        List<RetrievedChunk> chunks = new ArrayList<>();
        for (IndexedResource resource : indexed) {
            List<VectorHit> hits = vectorStore.search(
                new VectorSearchFilter(userId, resource.type(), resource.id(),
                    resource.contentVersion(), topKPerResource),
                queryVector);
            for (VectorHit hit : hits) {
                chunks.add(new RetrievedChunk(resource, hit));
            }
        }
        chunks.sort(Comparator.comparingDouble((RetrievedChunk chunk) -> chunk.hit().score()).reversed());
        return chunks.stream().limit(topK).toList();
    }

    private String generate(List<RetrievedChunk> chunks, String question) {
        StringBuilder context = new StringBuilder();
        for (int i = 0; i < chunks.size(); i++) {
            RetrievedChunk chunk = chunks.get(i);
            context.append('[').append(i + 1).append("] 《").append(chunk.resource().name()).append("》\n")
                .append(chunk.hit().content()).append('\n');
        }
        String userContent = "以下是知识库中的相关资料片段：\n\n" + context
            + "\n用户问题：" + question + "\n\n请依据上述资料回答。";
        try {
            return modelClientProvider.chatWithSystem(SYSTEM_PROMPT, userContent);
        } catch (IndexingException exception) {
            log.warn("文本模型调用失败: {}", exception.getMessage());
            throw new BusinessException(ResultCode.UPSTREAM_UNAVAILABLE, "AI 服务暂时不可用，请稍后重试");
        }
    }

    private static int version(Integer value) {
        return value == null ? 0 : value;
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

    private record IndexedResource(ResourceType type, long id, String name, int contentVersion) {
    }

    private record RetrievedChunk(IndexedResource resource, VectorHit hit) {
    }
}
