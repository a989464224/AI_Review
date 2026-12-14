package com.aireview.service;

import com.aireview.common.PageResult;
import com.aireview.dto.LoginLogVO;
import com.aireview.entity.LoginLog;
import com.aireview.mapper.LoginLogMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * 登录审计：登录/SSO 时写入；管理员按用户名、登录方式与结果分页查询。
 * 失败原因只进日志与审计表，不进对外响应。
 */
@Service
public class LoginLogService {
    static final int MAX_PAGE_SIZE = 100;
    static final int MAX_KEYWORD_LENGTH = 100;

    private final LoginLogMapper loginLogMapper;

    public LoginLogService(LoginLogMapper loginLogMapper) {
        this.loginLogMapper = loginLogMapper;
    }

    public void record(String username, String loginType, boolean success, String ip,
        String userAgent, String message) {
        LoginLog log = new LoginLog();
        log.setUsername(username);
        log.setLoginType(loginType);
        log.setSuccess(success);
        log.setClientIp(ip);
        log.setUserAgent(userAgent);
        log.setMessage(message);
        loginLogMapper.insert(log);
    }

    public PageResult<LoginLogVO> page(int page, int size, String username, String loginType,
        Boolean success, String keyword) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);

        LambdaQueryWrapper<LoginLog> query = Wrappers.<LoginLog>lambdaQuery();
        String safeUsername = trimToNull(username);
        if (safeUsername != null) {
            query.like(LoginLog::getUsername, safeUsername);
        }
        String safeType = trimToNull(loginType);
        if (safeType != null) {
            query.eq(LoginLog::getLoginType, safeType);
        }
        if (success != null) {
            query.eq(LoginLog::getSuccess, success);
        }
        String safeKeyword = trimToNull(keyword);
        if (safeKeyword != null) {
            String trimmed = safeKeyword.length() > MAX_KEYWORD_LENGTH
                ? safeKeyword.substring(0, MAX_KEYWORD_LENGTH) : safeKeyword;
            query.and(wrapper -> wrapper.like(LoginLog::getMessage, trimmed)
                .or().like(LoginLog::getClientIp, trimmed));
        }
        query.orderByDesc(LoginLog::getId);

        Page<LoginLog> result = loginLogMapper.selectPage(new Page<>(safePage, safeSize), query);
        List<LoginLogVO> records = result.getRecords().stream()
            .map(LoginLogService::toVO)
            .toList();
        return PageResult.of(records, result.getTotal(), safePage, safeSize);
    }

    private static LoginLogVO toVO(LoginLog log) {
        return new LoginLogVO(log.getId(), log.getUsername(), log.getLoginType(), log.getSuccess(),
            log.getClientIp(), log.getUserAgent(), log.getMessage(), log.getCreatedAt());
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
