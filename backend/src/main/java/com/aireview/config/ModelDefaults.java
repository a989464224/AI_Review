package com.aireview.config;

import com.aireview.dto.ModelConfig;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 大模型配置的环境变量默认值（来自 .env 注入）。
 *
 * <p>语义：数据库 instance_setting.MODEL 一旦被管理员保存过，即优先使用数据库值；
 * 数据库无值时回退到这里的环境变量默认值。这样既能在 .env 里给部署初始值，
 * 又允许管理员在后台在线覆盖。
 */
@Component
public class ModelDefaults {

    private final ModelConfig config;

    public ModelDefaults(
        @Value("${ai-review.model.embedding.base-url:https://api.siliconflow.cn/v1}") String embeddingBaseUrl,
        @Value("${ai-review.model.embedding.api-key:}") String embeddingApiKey,
        @Value("${ai-review.model.embedding.model:BAAI/bge-large-zh-v1.5}") String embeddingModel,
        @Value("${ai-review.model.text.base-url:https://api.deepseek.com}") String textBaseUrl,
        @Value("${ai-review.model.text.api-key:}") String textApiKey,
        @Value("${ai-review.model.text.model:deepseek-chat}") String textModel) {
        this.config = new ModelConfig(
            new ModelConfig.ModelTarget(true, embeddingBaseUrl, embeddingApiKey, embeddingModel),
            new ModelConfig.ModelTarget(true, textBaseUrl, textApiKey, textModel));
    }

    /** 环境变量注入的默认配置。 */
    public ModelConfig get() {
        return config;
    }
}
