package com.aireview.service.impl;

import com.aireview.dto.UserDirectoryVO;
import com.aireview.entity.User;
import com.aireview.mapper.UserMapper;
import com.aireview.service.UserDirectoryService;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * 用户目录实现：只查启用中的用户，且只返回 id/用户名/昵称，
 * 不会把邮箱、手机号等资料暴露给普通用户。
 */
@Service
public class UserDirectoryServiceImpl implements UserDirectoryService {

    private static final int MAX_LIMIT = 20;

    private final UserMapper userMapper;

    public UserDirectoryServiceImpl(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    @Override
    public List<UserDirectoryVO> search(String keyword, int limit) {
        String needle = keyword == null ? "" : keyword.trim();
        if (needle.isEmpty()) {
            return List.of();
        }
        int size = Math.min(Math.max(limit, 1), MAX_LIMIT);
        List<User> users = userMapper.selectList(Wrappers.<User>lambdaQuery()
            .eq(User::getStatus, 1)
            .and(w -> w.like(User::getUsername, needle).or().like(User::getNickname, needle))
            // size 已钳制为 1~20 的整数，不存在注入风险
            .last("LIMIT " + size));
        return users.stream()
            .map(user -> new UserDirectoryVO(user.getId(), user.getUsername(), user.getNickname()))
            .toList();
    }
}
