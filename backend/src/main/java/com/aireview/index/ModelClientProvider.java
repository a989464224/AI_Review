package com.aireview.index;

import com.aireview.dto.ModelConfig;
import com.aireview.dto.TextModel;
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
        return chat(content, null);
    }

    /**
     * 按可选模型 id 调用文本模型生成回复。
     * modelId 为空或在可选列表中找不到时，回退到 MODEL.text 的默认配置。
     */
    public String chat(String content, String modelId) {
        ModelConfig.ModelTarget target = resolveTextTarget(modelId);
        return new QwenTextModelClient(target.baseUrl(), target.apiKey(), target.model(), objectMapper)
            .chat(content);
    }

    /** 按当前配置调用文本模型生成回复（带可选系统提示词）。 */
    public String chatWithSystem(String systemPrompt, String content) {
        return chatWithSystem(systemPrompt, content, null);
    }

    /** 按可选模型 id 调用文本模型生成回复（带系统提示词）。 */
    public String chatWithSystem(String systemPrompt, String content, String modelId) {
        ModelConfig.ModelTarget target = resolveTextTarget(modelId);
        return new QwenTextModelClient(target.baseUrl(), target.apiKey(), target.model(), objectMapper)
            .chat(systemPrompt, content);
    }

    /**
     * 会话标题摘要：用文本模型把首条提问概括为一句简短标题，不回答问题本身。
     */
    public String summarizeTitle(String question, String modelId) {
        String systemPrompt =
            "你是会话标题生成器。你的唯一任务：为「用户输入」生成一个能概括其主题的简短中文标题。\n"
                + "严格要求：\n"
                + "1. 标题不超过 20 个汉字，提炼核心主题，可以是短语，不要原样截取长句；\n"
                + "2. 只输出标题本身，不加引号、编号、句尾标点、前缀或任何解释；\n"
                + "3. 不要回答用户的问题，不要复述本任务要求；\n"
                + "4. 必须使用中文。";
        return chatWithSystem(systemPrompt, "用户输入：" + question, modelId);
    }

    /**
     * 增强提示词：用文本模型把用户输入改写为更清晰、具体的提示词，保持原意、不编造事实。
     */
    public String enhancePrompt(String question, String modelId) {
        String systemPrompt =
            "你是提示词优化助手。你的唯一任务：把「用户输入」改写为一条清晰、具体、可直接使用的中文提示词。\n"
                + "严格要求：\n"
                + "1. 保留用户原始意图与关键约束，不编造原文没有的事实或细节；\n"
                + "2. 补足必要的任务动作（说明、列举、比较、分析等）与回答要求，使其可独立使用；\n"
                + "3. 不要回答问题本身，不要解释改写过程，不要复述本任务要求；\n"
                + "4. 只输出改写后的提示词文本，不加引号、编号、标题或任何前缀。";
        return chatWithSystem(systemPrompt, "用户输入：" + question, modelId);
    }

    /** 解析目标文本模型：优先按 id 命中可选模型，否则回退默认 text 配置。 */
    private ModelConfig.ModelTarget resolveTextTarget(String modelId) {
        if (modelId != null && !modelId.isBlank()) {
            for (TextModel candidate : instanceSettingService.getTextModels()) {
                if (candidate.enabled() && modelId.equals(candidate.id())) {
                    ModelConfig.ModelTarget target = new ModelConfig.ModelTarget(
                        true, candidate.baseUrl(), candidate.apiKey(), candidate.model());
                    assertConfigured(target, "文本模型");
                    return target;
                }
            }
        }
        ModelConfig.ModelTarget target = instanceSettingService.getModel().text();
        assertConfigured(target, "文本模型");
        return target;
    }

    /**
     * 语音转文字：复用嵌入式模型配置里的 SiliconFlow baseUrl 与 apiKey，
     * 使用免费模型 FunAudioLLM/SenseVoiceSmall，无需单独申请密钥。
     */
    public String transcribe(byte[] audio, String filename, String contentType) {
        ModelConfig.ModelTarget target = instanceSettingService.getModel().embedding();
        assertConfigured(target, "语音识别（复用嵌入模型配置）");
        return new SiliconFlowTranscriptionClient(target.baseUrl(), target.apiKey(), objectMapper)
            .transcribe(audio, filename, contentType);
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
