package com.aireview.index;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

/**
 * 通用文本（大语言）模型客户端，遵循 OpenAI 兼容 chat completions 协议：
 * {@code POST {baseUrl}/chat/completions}。
 *
 * <p>地址、密钥与模型名均由配置注入，不写死任何厂商专属路径。适配 DeepSeek、
 * Kimi、GLM、通义千问（OpenAI 兼容模式）等绝大多数提供 OpenAI 兼容接口的厂商。
 * Base URL 按厂商要求填到根域名即可（如 DeepSeek 填 {@code https://api.deepseek.com}，
 * 通义百炼兼容模式填 {@code https://dashscope.aliyuncs.com/compatible-mode/v1}）。
 */
public class QwenTextModelClient {

    private static final String CHAT_PATH = "/chat/completions";

    private final RestClient restClient;
    private final String apiKey;
    private final String model;
    private final ObjectMapper objectMapper;

    public QwenTextModelClient(String baseUrl, String apiKey, String model, ObjectMapper objectMapper) {
        this.restClient = RestClient.builder().baseUrl(baseUrl).build();
        this.apiKey = apiKey;
        this.model = model;
        this.objectMapper = objectMapper;
    }

    /**
     * 单次调用结果：回复正文 + 上游返回的 token 用量（上游未返回时均为 0）。
     *
     * <p>{@code usage} 是 OpenAI 兼容协议的标准字段，DeepSeek / 硅基流动 / 通义兼容模式都会回传，
     * 大屏的 Token 统计直接取这里的真实值，不做估算。
     */
    public record Result(String content, int promptTokens, int completionTokens) {
    }

    /**
     * 发送一条用户消息，返回模型回复与用量。
     *
     * @param content 用户消息内容
     * @throws IndexingException 网络、鉴权或响应结构异常时抛出
     */
    public Result chat(String content) {
        return chat(null, content);
    }

    /**
     * 发送一条带可选系统提示词的用户消息，返回模型回复与用量。
     *
     * @param systemPrompt 系统提示词；为 {@code null} 或空时不发送 system 消息
     * @param content      用户消息内容
     * @throws IndexingException 网络、鉴权或响应结构异常时抛出
     */
    public Result chat(String systemPrompt, String content) {
        ObjectNode body = objectMapper.createObjectNode();
        body.put("model", model);
        ArrayNode messages = body.putArray("messages");
        if (systemPrompt != null && !systemPrompt.isBlank()) {
            ObjectNode systemMessage = messages.addObject();
            systemMessage.put("role", "system");
            systemMessage.put("content", systemPrompt);
        }
        ObjectNode userMessage = messages.addObject();
        userMessage.put("role", "user");
        userMessage.put("content", content);

        JsonNode response;
        try {
            String raw = restClient.post()
                .uri(CHAT_PATH)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body.toString())
                .retrieve()
                .body(String.class);
            response = objectMapper.readTree(raw);
        } catch (Exception exception) {
            throw new IndexingException("文本模型调用失败: " + exception.getMessage(), exception);
        }

        JsonNode choices = response.path("choices");
        if (!choices.isArray() || choices.isEmpty()) {
            throw new IndexingException("文本模型响应缺少 choices");
        }
        JsonNode contentNode = choices.get(0).path("message").path("content");
        if (!contentNode.isTextual()) {
            throw new IndexingException("文本模型响应缺少 message.content");
        }
        JsonNode usage = response.path("usage");
        return new Result(contentNode.asText(),
            usage.path("prompt_tokens").asInt(0),
            usage.path("completion_tokens").asInt(0));
    }
}
