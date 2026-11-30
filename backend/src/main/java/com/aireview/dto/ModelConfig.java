package com.aireview.dto;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * 大模型配置（对应 instance_setting.MODEL）。
 *
 * <p>按用途分成两类模型，各自独立配置地址、密钥与模型名：
 * <ul>
 *   <li>{@link #embedding()}：嵌入式模型，用于把文本切片转成向量；</li>
 *   <li>{@link #text()}：文本模型（大语言模型），用于生成/问答等文本任务。</li>
 * </ul>
 * 每类均遵循 OpenAI 兼容协议（阿里云百炼 DashScope），仅在请求路径与请求体上略有差异。
 */
public record ModelConfig(
    ModelTarget embedding,
    ModelTarget text) {

    /** 单类模型的接入参数。 */
    public record ModelTarget(
        boolean enabled,
        String baseUrl,
        String apiKey,
        String model) {

        public static ModelTarget defaults(boolean enabled, String baseUrl, String model) {
            return new ModelTarget(enabled, baseUrl, "", model);
        }
    }

    private static final ObjectMapper MAPPER = new ObjectMapper();

    /** 默认：嵌入走通用 OpenAI 兼容 embeddings，文本走通用 chat completions，均未启用。 */
    public static ModelConfig defaults() {
        return new ModelConfig(
            ModelTarget.defaults(false, "https://api.siliconflow.cn/v1", "BAAI/bge-large-zh-v1.5"),
            ModelTarget.defaults(false, "https://api.deepseek.com", "deepseek-chat"));
    }

    public static ModelConfig fromJson(String value) {
        ModelConfig defaults = defaults();
        if (value == null || value.isBlank()) {
            return defaults;
        }
        try {
            JsonNode node = MAPPER.readTree(value);
            if (!node.isObject()) {
                return defaults;
            }
            return new ModelConfig(
                parseTarget(node.get("embedding"), defaults.embedding()),
                parseTarget(node.get("text"), defaults.text()));
        } catch (Exception exception) {
            return defaults;
        }
    }

    private static ModelTarget parseTarget(JsonNode node, ModelTarget defaults) {
        if (node == null || !node.isObject()) {
            return defaults;
        }
        boolean enabled = node.has("enabled") && node.get("enabled").isBoolean()
            ? node.get("enabled").asBoolean() : defaults.enabled();
        String baseUrl = node.has("baseUrl") && node.get("baseUrl").isTextual()
            ? node.get("baseUrl").asText() : defaults.baseUrl();
        String apiKey = node.has("apiKey") && node.get("apiKey").isTextual()
            ? node.get("apiKey").asText() : defaults.apiKey();
        String model = node.has("model") && node.get("model").isTextual()
            ? node.get("model").asText() : defaults.model();
        return new ModelTarget(enabled, baseUrl, apiKey, model);
    }

    public static boolean isValidJson(String value) {
        if (value == null || value.isBlank()) {
            return true;
        }
        try {
            return MAPPER.readTree(value).isObject();
        } catch (Exception exception) {
            return false;
        }
    }

    public String toJson() {
        try {
            return MAPPER.writeValueAsString(this);
        } catch (Exception exception) {
            return "{\"embedding\":{\"enabled\":false},\"text\":{\"enabled\":false}}";
        }
    }

    /** 校验并规范化：去掉地址首尾空白与尾部斜杠，密钥与模型名去首尾空白。 */
    public ModelConfig normalize() {
        return new ModelConfig(normalizeTarget(embedding), normalizeTarget(text));
    }

    private ModelTarget normalizeTarget(ModelTarget target) {
        if (target == null) {
            return null;
        }
        String baseUrl = target.baseUrl() == null || target.baseUrl().isBlank()
            ? "" : target.baseUrl().trim().replaceAll("/+$", "");
        String apiKey = target.apiKey() == null ? "" : target.apiKey().trim();
        String model = target.model() == null ? "" : target.model().trim();
        return new ModelTarget(target.enabled(), baseUrl, apiKey, model);
    }
}
