package com.aireview.controller;

import com.aireview.common.Result;
import com.aireview.dto.UserDirectoryVO;
import com.aireview.service.UserDirectoryService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户检索（任意登录用户可访问）：知识库拥有者邀请成员时用来找人。
 *
 * <p>只返回 id / 用户名 / 昵称，且必须带关键词，不提供「列出全部用户」的入口。
 */
@RestController
@RequestMapping("/api/users")
public class UserDirectoryController {

    private final UserDirectoryService userDirectoryService;

    public UserDirectoryController(UserDirectoryService userDirectoryService) {
        this.userDirectoryService = userDirectoryService;
    }

    @GetMapping("/search")
    public Result<List<UserDirectoryVO>> search(
        @RequestParam(required = false, defaultValue = "") String keyword,
        @RequestParam(required = false, defaultValue = "10") int limit) {
        return Result.ok(userDirectoryService.search(keyword, limit));
    }
}
