package com.aireview.dto;

/** 用户检索结果：只暴露邀请成员所需的最小信息（id / 用户名 / 昵称）。 */
public record UserDirectoryVO(Long id, String username, String nickname) {
}
