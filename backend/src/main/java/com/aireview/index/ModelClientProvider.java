package com.aireview.index;

import com.aireview.dto.ModelConfig;
import com.aireview.service.InstanceSettingService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * 模型客户端提供者：每次调用都从 {@link InstanceSettingService} 读取最新的大模型配置，
 * 动态构造嵌入/文本客户端，从而让管理后台保存的配置立即生效，无需重启。
 *
 * <p>同时提供连通性测试能力：嵌入模型发送一个词验证能否返回向量，文本模型发送一条
 * 消息验证能否返回回复。
 */
@Component
public class ModelClientProvider {

    private final InstanceSettingService instanceSettingService;
    private final ObjectMapper objectMapper;

    public ModelClientProvider(InstanceSettingService instanceSettingService, ObjectMapper objectMapper) {
        this.instanceSettingService = instanceSettingService;
        this.objectMapper = objectMapper;
    }

    /** 按当前配置对文本列表做嵌入。 */
    public List<float[]> embed(List<String> texts) {
        ModelConfig.ModelTarget target = instanceSettingService.getModel().embedding();
        assertConfigured(target, "嵌入式模型");
        return new QianwenEmbeddingClient(target.baseUrl(), target.apiKey(), target.model(), objectMapper)
            .embed(texts);
    }

    /** 按当前配置调用文本模型生成回复。 */
    public String chat(String content) {
        ModelConfig.ModelTarget target = instanceSettingService.getModel().text();
        assertConfigured(target, "文本模型");
        return new QwenTextModelClient(target.baseUrl(), target.apiKey(), target.model(), objectMapper)
            .chat(content);
    }

    /** 按当前配置调用文本模型生成回复（带可选系统提示词）。 */
    public String chatWithSystem(String systemPrompt, String content) {
        ModelConfig.ModelTarget target = instanceSettingService.getModel().text();
        assertConfigured(target, "文本模型");
        return new QwenTextModelClient(target.baseUrl(), target.apiKey(), target.model(), objectMapper)
            .chat(systemPrompt, content);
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
        new QwenTextModelClient(target.baseUrl(), target.apiKey(), target.model(), objectMapper)
            .chat("请回复两个字：联通");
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
