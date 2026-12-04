package com.aireview.dto;

/**
 * 模型连通性测试结果。测试失败时不抛异常（避免落到全局 500），
 * 而是以 {@code success=false} 附带可读原因返回，便于前端直接展示。
 */
public record ModelTestVO(
    boolean success,
    String message) {

    public static ModelTestVO ok(String message) {
        return new ModelTestVO(true, message);
    }

    public static ModelTestVO fail(String message) {
        return new ModelTestVO(false, message);
    }
}
