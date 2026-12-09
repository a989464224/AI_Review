package com.aireview.dto;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;

/**
 * 可选文本模型条目（问答页模型切换使用）。
 *
 * <p>所有可选文本模型统一存于 instance_setting 的 {@code TEXT_MODELS} 键，
 * 值为本对象的 JSON 数组。前端只拿到脱敏后的可见字段（不含 apiKey）。
 */
public record TextModel(
    String id,
    String name,
    String baseUrl,
    String apiKey,
    String model,
    boolean enabled) {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    /** 问答页可见的精简视图：刻意不含 apiKey。 */
    public record Option(String id, String name, boolean enabled) {}

    public Option toOption() {
        return new Option(id, name, enabled);
    }

    public static boolean isValidJson(String value) {
        if (value == null || value.isBlank()) {
            return true;
        }
        try {
            return MAPPER.readTree(value).isArray();
        } catch (Exception exception) {
            return false;
        }
    }

    public static List<TextModel> fromJson(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        try {
            JsonNode node = MAPPER.readTree(value);
            if (!node.isArray()) {
                return List.of();
            }
            List<TextModel> result = new ArrayList<>();
            for (JsonNode item : node) {
                String id = text(item, "id");
                String name = text(item, "name");
                String baseUrl = text(item, "baseUrl");
                String apiKey = text(item, "apiKey");
                String model = text(item, "model");
                boolean enabled = item.has("enabled") && item.get("enabled").isBoolean()
                    && item.get("enabled").asBoolean();
                if (id == null || name == null) {
                    continue;
                }
                result.add(new TextModel(id, name, baseUrl, apiKey, model, enabled));
            }
            return result;
        } catch (Exception exception) {
            return List.of();
        }
    }

    private static String text(JsonNode node, String field) {
        return node.has(field) && node.get(field).isTextual() ? node.get(field).asText() : null;
    }

    /** 规范化：去首尾空白，生成稳定 id（缺省时用 model 名）。 */
    public TextModel normalize() {
        String normalizedId = id == null || id.isBlank()
            ? (model == null ? "" : model.trim()) : id.trim();
        String normalizedName = name == null || name.isBlank() ? normalizedId : name.trim();
        return new TextModel(
            normalizedId,
            normalizedName,
            baseUrl == null ? "" : baseUrl.trim().replaceAll("/+$", ""),
            apiKey == null ? "" : apiKey.trim(),
            model == null ? "" : model.trim(),
            enabled);
    }

    public String toJson() {
        try {
            return MAPPER.writeValueAsString(this);
        } catch (Exception exception) {
            return "{}";
        }
    }

    public static String toJson(List<TextModel> models) {
        try {
            return MAPPER.writeValueAsString(models);
        } catch (Exception exception) {
            return "[]";
        }
    }
}
