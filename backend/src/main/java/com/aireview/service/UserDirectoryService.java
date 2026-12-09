package com.aireview.service;

import com.aireview.dto.UserDirectoryVO;
import java.util.List;

/** 用户目录：给「邀请知识库成员」提供按用户名/昵称检索的能力。 */
public interface UserDirectoryService {

    /**
     * 按关键词检索启用中的用户。
     *
     * @param keyword 用户名或昵称片段，为空返回空列表（避免无意拉全表）
     * @param limit   返回条数上限，内部钳制在 1~20
     */
    List<UserDirectoryVO> search(String keyword, int limit);
}
