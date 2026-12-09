package com.aireview.index;

import com.aireview.dto.ModelConfig;
import com.aireview.service.InstanceSettingService;
import com.aireview.service.impl.TokenUsageRecorder;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * 模型客户端提供者：每次调用都从 {@link InstanceSettingService} 读取最新的大模型配置，
 * 动态构造嵌入/文本客户端，从而让管理后台保存的配置立即生效，无需重启。
 *
 * <p>同时负责两件事：
 * <ul>
 *   <li>连通性测试：嵌入模型嵌一个词、文本模型回一条消息；</li>
 *   <li>Token 记账：文本模型调用成功后按场景记一条用量，供数字大屏统计。</li>
 * </ul>
 */
@Component
public class ModelClientProvider {

    /** 普通聊天。 */
    public static final String SCENE_CHAT = "CHAT";
    /** 知识库问答（RAG）。 */
    public static final String SCENE_RAG = "RAG";
    /** 管理后台连通性测试。 */
    public static final String SCENE_TEST = "TEST";

    private final InstanceSettingService instanceSettingService;
    private final TokenUsageRecorder tokenUsageRecorder;
    private final ObjectMapper objectMapper;

    public ModelClientProvider(InstanceSettingService instanceSettingService,
        TokenUsageRecorder tokenUsageRecorder, ObjectMapper objectMapper) {
        this.instanceSettingService = instanceSettingService;
        this.tokenUsageRecorder = tokenUsageRecorder;
        this.objectMapper = objectMapper;
    }

    /** 按当前配置对文本列表做嵌入。 */
    public List<float[]> embed(List<String> texts) {
        ModelConfig.ModelTarget target = instanceSettingService.getModel().embedding();
        assertConfigured(target, "嵌入式模型");
        return new QianwenEmbeddingClient(target.baseUrl(), target.apiKey(), target.model(), objectMapper)
            .embed(texts);
    }

    /** 按当前配置调用文本模型生成回复，默认计入「普通聊天」。 */
    public String chat(String content) {
        return chat(content, SCENE_CHAT);
    }

    /** 按当前配置调用文本模型生成回复，并按指定场景记账。 */
    public String chat(String content, String scene) {
        ModelConfig.ModelTarget target = instanceSettingService.getModel().text();
        assertConfigured(target, "文本模型");
        QwenTextModelClient.Result result = new QwenTextModelClient(target.baseUrl(), target.apiKey(),
            target.model(), objectMapper).chat(content);
        tokenUsageRecorder.record(scene, target.model(), result.promptTokens(), result.completionTokens());
        return result.content();
    }

    /** 按当前配置调用文本模型生成回复（带可选系统提示词），默认计入「普通聊天」。 */
    public String chatWithSystem(String systemPrompt, String content) {
        return chatWithSystem(systemPrompt, content, SCENE_CHAT);
    }

    /** 按当前配置调用文本模型生成回复（带可选系统提示词），并按指定场景记账。 */
    public String chatWithSystem(String systemPrompt, String content, String scene) {
        ModelConfig.ModelTarget target = instanceSettingService.getModel().text();
        assertConfigured(target, "文本模型");
        QwenTextModelClient.Result result = new QwenTextModelClient(target.baseUrl(), target.apiKey(),
            target.model(), objectMapper).chat(systemPrompt, content);
        tokenUsageRecorder.record(scene, target.model(), result.promptTokens(), result.completionTokens());
        return result.content();
    }

    /** 嵌入式模型连通性测试：嵌入一个固定词，成功即视为联通。 */
    public void testEmbedding() {
        ModelConfig.ModelTarget target = instanceSettingService.getModel().embedding();
        assertConfigured(target, "嵌入式模型");
        new QianwenEmbeddingClient(target.baseUrl(), target.apiKey(), target.model(), objectMapper)
            .embed(List.of("连通性测试"));
    }

    /** 文本模型连通性测试：发送一条固定消息，成功返回即视为联通。 */
    public void testText() {
        ModelConfig.ModelTarget target = instanceSettingService.getModel().text();
        assertConfigured(target, "文本模型");
        QwenTextModelClient.Result result = new QwenTextModelClient(target.baseUrl(), target.apiKey(),
            target.model(), objectMapper).chat("请回复两个字：联通");
        tokenUsageRecorder.record(SCENE_TEST, target.model(), result.promptTokens(),
            result.completionTokens());
    }

    private void assertConfigured(ModelConfig.ModelTarget target, String label) {
        if (target == null || target.baseUrl() == null || target.baseUrl().isBlank()) {
            throw new IndexingException(label + "未配置 Base URL");
        }
        if (target.apiKey() == null || target.apiKey().isBlank()) {
            throw new IndexingException(label + "未配置 API Key");
        }
        if (target.model() == null || target.model().isBlank()) {
            throw new IndexingException(label + "未配置模型名称");
        }
    }
}
