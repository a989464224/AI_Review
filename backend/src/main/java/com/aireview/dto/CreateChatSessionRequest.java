package com.aireview.dto;

/** 新建会话请求。mode 保留兼容旧客户端，服务端不再区分会话类型。 */
public record CreateChatSessionRequest(String mode, String title) {
}
