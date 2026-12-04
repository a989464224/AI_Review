package com.aireview.index;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

/**
 * 通用文本嵌入客户端，遵循 OpenAI 兼容 embeddings 协议：
 * {@code POST {baseUrl}/embeddings}，请求体 {@code {model, input}}，
 * 响应 {@code data[].embedding}。
 *
 * <p>模型、地址与密钥均由配置注入，不写死任何厂商专属路径。适配硅基流动、
 * OpenAI、通义百炼（OpenAI 兼容模式）等提供 OpenAI 兼容 embeddings 接口的厂商。
 * 注意：DeepSeek 不提供 embeddings 接口，嵌入模型需另配一个支持该协议的供应商。
 */
public class QianwenEmbeddingClient implements EmbeddingClient {
    private static final String EMBED_PATH = "/embeddings";
    private static final int DEFAULT_BATCH_SIZE = 10;

    private final RestClient restClient;
    private final String apiKey;
    private final String model;
    private final ObjectMapper objectMapper;
    private final int batchSize;

    public QianwenEmbeddingClient(String baseUrl, String apiKey, String model, ObjectMapper objectMapper) {
        this(baseUrl, apiKey, model, objectMapper, DEFAULT_BATCH_SIZE);
    }

    public QianwenEmbeddingClient(String baseUrl, String apiKey, String model, ObjectMapper objectMapper,
        int batchSize) {
        if (batchSize <= 0) {
            throw new IllegalArgumentException("batchSize 必须为正数");
        }
        this.restClient = RestClient.builder().baseUrl(baseUrl).build();
        this.apiKey = apiKey;
        this.model = model;
        this.objectMapper = objectMapper;
        this.batchSize = batchSize;
    }

    @Override
    public List<float[]> embed(List<String> texts) {
        if (texts == null || texts.isEmpty()) {
            return List.of();
        }
        List<float[]> result = new ArrayList<>(texts.size());
        for (int from = 0; from < texts.size(); from += batchSize) {
            int to = Math.min(from + batchSize, texts.size());
            result.addAll(embedBatch(texts.subList(from, to)));
        }
        return result;
    }

    private List<float[]> embedBatch(List<String> texts) {
        ObjectNode body = objectMapper.createObjectNode();
        body.put("model", model);
        ArrayNode input = body.putArray("input");
        texts.forEach(input::add);

        JsonNode response;
        try {
            String raw = restClient.post()
                .uri(EMBED_PATH)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body.toString())
                .retrieve()
                .body(String.class);
            response = objectMapper.readTree(raw);
        } catch (Exception exception) {
            throw new IndexingException("嵌入模型调用失败: " + exception.getMessage(), exception);
        }

        JsonNode data = response.path("data");
        if (!data.isArray()) {
            throw new IndexingException("嵌入模型响应缺少 data 数组");
        }
        List<float[]> result = new ArrayList<>(texts.size());
        for (JsonNode item : data) {
            JsonNode vec = item.path("embedding");
            if (!vec.isArray()) {
                throw new IndexingException("嵌入模型响应缺少 data[].embedding");
            }
            float[] vector = new float[vec.size()];
            for (int i = 0; i < vec.size(); i++) {
                vector[i] = (float) vec.get(i).asDouble();
            }
            result.add(vector);
        }
        if (result.size() != texts.size()) {
            throw new IndexingException("嵌入模型返回向量条数与输入不一致");
        }
        return result;
    }
}
