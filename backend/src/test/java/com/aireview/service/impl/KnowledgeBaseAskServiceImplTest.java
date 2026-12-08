package com.aireview.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import com.aireview.common.BusinessException;
import com.aireview.dto.KnowledgeBaseAskRequest;
import com.aireview.dto.KnowledgeBaseAskResponse;
import com.aireview.dto.KnowledgeBaseResourceVO;
import com.aireview.entity.Document;
import com.aireview.entity.Note;
import com.aireview.index.IndexingException;
import com.aireview.index.ModelClientProvider;
import com.aireview.index.VectorHit;
import com.aireview.index.VectorStore;
import com.aireview.mapper.DocumentMapper;
import com.aireview.mapper.NoteMapper;
import com.aireview.service.KnowledgeBaseService;
import com.aireview.util.UserContext;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class KnowledgeBaseAskServiceImplTest {
    @Mock private KnowledgeBaseService knowledgeBaseService;
    @Mock private NoteMapper noteMapper;
    @Mock private DocumentMapper documentMapper;
    @Mock private VectorStore vectorStore;
    @Mock private ModelClientProvider modelClientProvider;

    private KnowledgeBaseAskServiceImpl service;

    @BeforeEach
    void setUp() {
        UserContext.set(42L);
        service = new KnowledgeBaseAskServiceImpl(knowledgeBaseService, noteMapper, documentMapper,
            vectorStore, modelClientProvider, 3, 5);
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    @Test
    void throwsWhenNoIndexedResources() {
        when(knowledgeBaseService.listResources(10L)).thenReturn(List.of());

        BusinessException exception = assertThrows(BusinessException.class,
            () -> service.ask(10L, new KnowledgeBaseAskRequest("问题")));

        assertThat(exception.getCode()).isEqualTo(400);
    }

    @Test
    void returnsAnswerWithCitations() {
        when(knowledgeBaseService.listResources(10L)).thenReturn(List.of(
            new KnowledgeBaseResourceVO(1L, "NOTE", "笔记A", "INDEXED", null),
            new KnowledgeBaseResourceVO(2L, "DOCUMENT", "文件B", "INDEXED", null)));
        when(noteMapper.selectBatchIds(anyList())).thenReturn(List.of(note(1L, 3)));
        when(documentMapper.selectBatchIds(anyList())).thenReturn(List.of(document(2L, 5)));
        when(modelClientProvider.embed(anyList())).thenReturn(List.of(new float[] {0.5f}));
        when(vectorStore.search(any(), any())).thenReturn(List.of(
            new VectorHit(100L, 1L, 3, "片段内容", 0.9f)));
        when(modelClientProvider.chatWithSystem(anyString(), anyString())).thenReturn("回答内容");

        KnowledgeBaseAskResponse response = service.ask(10L, new KnowledgeBaseAskRequest("问题"));

        assertThat(response.answer()).isEqualTo("回答内容");
        assertThat(response.citations()).hasSize(2);
        assertThat(response.citations().get(0).resourceName()).isEqualTo("笔记A");
        assertThat(response.citations().get(1).resourceName()).isEqualTo("文件B");
    }

    @Test
    void returnsNotFoundWhenNoHits() {
        when(knowledgeBaseService.listResources(10L)).thenReturn(List.of(
            new KnowledgeBaseResourceVO(1L, "NOTE", "笔记A", "INDEXED", null)));
        when(noteMapper.selectBatchIds(anyList())).thenReturn(List.of(note(1L, 3)));
        when(modelClientProvider.embed(anyList())).thenReturn(List.of(new float[] {0.5f}));
        when(vectorStore.search(any(), any())).thenReturn(List.of());

        KnowledgeBaseAskResponse response = service.ask(10L, new KnowledgeBaseAskRequest("问题"));

        assertThat(response.answer()).contains("未找到");
        assertThat(response.citations()).isEmpty();
    }

    @Test
    void mapsEmbeddingFailureToUnavailable() {
        when(knowledgeBaseService.listResources(10L)).thenReturn(List.of(
            new KnowledgeBaseResourceVO(1L, "NOTE", "笔记A", "INDEXED", null)));
        when(noteMapper.selectBatchIds(anyList())).thenReturn(List.of(note(1L, 3)));
        when(modelClientProvider.embed(anyList())).thenThrow(new IndexingException("嵌入失败"));

        BusinessException exception = assertThrows(BusinessException.class,
            () -> service.ask(10L, new KnowledgeBaseAskRequest("问题")));

        assertThat(exception.getCode()).isEqualTo(503);
    }

    @Test
    void mapsChatFailureToUnavailable() {
        when(knowledgeBaseService.listResources(10L)).thenReturn(List.of(
            new KnowledgeBaseResourceVO(1L, "NOTE", "笔记A", "INDEXED", null)));
        when(noteMapper.selectBatchIds(anyList())).thenReturn(List.of(note(1L, 3)));
        when(modelClientProvider.embed(anyList())).thenReturn(List.of(new float[] {0.5f}));
        when(vectorStore.search(any(), any())).thenReturn(List.of(
            new VectorHit(100L, 1L, 3, "片段内容", 0.9f)));
        when(modelClientProvider.chatWithSystem(anyString(), anyString()))
            .thenThrow(new IndexingException("文本模型失败"));

        BusinessException exception = assertThrows(BusinessException.class,
            () -> service.ask(10L, new KnowledgeBaseAskRequest("问题")));

        assertThat(exception.getCode()).isEqualTo(503);
    }

    @Test
    void mapsVectorSearchFailureToUnavailable() {
        when(knowledgeBaseService.listResources(10L)).thenReturn(List.of(
            new KnowledgeBaseResourceVO(1L, "NOTE", "笔记A", "INDEXED", null)));
        when(noteMapper.selectBatchIds(anyList())).thenReturn(List.of(note(1L, 3)));
        when(modelClientProvider.embed(anyList())).thenReturn(List.of(new float[] {0.5f}));
        when(vectorStore.search(any(), any())).thenThrow(new RuntimeException("milvus down"));

        BusinessException exception = assertThrows(BusinessException.class,
            () -> service.ask(10L, new KnowledgeBaseAskRequest("问题")));

        assertThat(exception.getCode()).isEqualTo(503);
    }

    private static Note note(long id, int contentVersion) {
        Note note = new Note();
        note.setId(id);
        note.setContentVersion(contentVersion);
        return note;
    }

    private static Document document(long id, int contentVersion) {
        Document document = new Document();
        document.setId(id);
        document.setContentVersion(contentVersion);
        return document;
    }
}
