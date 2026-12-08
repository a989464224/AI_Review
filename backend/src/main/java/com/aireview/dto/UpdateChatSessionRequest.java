package com.aireview.dto;

/**
 * 更新会话请求。title 为 null 表示不改名；selectedScope 为 null 表示不改动范围，
 * 传入空对象表示清空范围（回到普通聊天）。
 */
public record UpdateChatSessionRequest(String title, SelectedScope selectedScope) {
}
