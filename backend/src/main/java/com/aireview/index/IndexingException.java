package com.aireview.index;

/**
 * 索引流水线内部错误（嵌入或向量库调用失败）。由 {@code IndexingServiceImpl} 捕获后
 * 将资料标记为 FAILED 并记录原因，不向业务层抛回。
 */
public class IndexingException extends RuntimeException {
    /** 配置缺失类错误的固定前缀，见 {@code ModelClientProvider#assertConfigured}。 */
    private static final String CONFIG_PREFIX = "未配置";

    public IndexingException(String message) {
        super(message);
    }

    public IndexingException(String message, Throwable cause) {
        super(message, cause);
    }

    /**
     * 是否属于「模型参数没配好」这类可自助修复的问题。
     * 这类文案不含上游细节，可以直接展示给用户，帮助其定位到后台配置页。
     */
    public boolean isConfigurationError() {
        String message = getMessage();
        return message != null && message.contains(CONFIG_PREFIX);
    }
}
