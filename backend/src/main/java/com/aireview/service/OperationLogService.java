package com.aireview.service;

import com.aireview.common.PageResult;
import com.aireview.dto.OperationLogVO;
import com.aireview.entity.OperationLog;
import com.aireview.mapper.OperationLogMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import org.springframework.stereotype.Service;

/** 操作日志：由 {@code OperationLogAspect} 写入，管理员按模块 / 用户 / 结果分页查询。 */
@Service
public class OperationLogService {
    static final int MAX_PAGE_SIZE = 100;
    static final int MAX_KEYWORD_LENGTH = 100;

    private final OperationLogMapper operationLogMapper;

    public OperationLogService(OperationLogMapper operationLogMapper) {
        this.operationLogMapper = operationLogMapper;
    }

    /** 写入一条操作日志；失败向上抛，由切面捕获后只打 warn，不影响业务。 */
    public void record(OperationLog entry) {
        operationLogMapper.insert(entry);
    }

    public PageResult<OperationLogVO> page(int page, int size, String module, String username,
        Boolean success, String keyword) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);

        LambdaQueryWrapper<OperationLog> query = Wrappers.<OperationLog>lambdaQuery();
        String safeModule = trimToNull(module);
        if (safeModule != null) {
            query.eq(OperationLog::getModule, safeModule);
        }
        String safeUsername = trimToNull(username);
        if (safeUsername != null) {
            query.like(OperationLog::getUsername, safeUsername);
        }
        if (success != null) {
            query.eq(OperationLog::getSuccess, success);
        }
        String safeKeyword = trimToNull(keyword);
        if (safeKeyword != null) {
            String trimmed = safeKeyword.length() > MAX_KEYWORD_LENGTH
                ? safeKeyword.substring(0, MAX_KEYWORD_LENGTH) : safeKeyword;
            query.and(wrapper -> wrapper.like(OperationLog::getUri, trimmed)
                .or().like(OperationLog::getAction, trimmed));
        }
        query.orderByDesc(OperationLog::getId);

        Page<OperationLog> result = operationLogMapper.selectPage(new Page<>(safePage, safeSize), query);
        List<OperationLogVO> records = result.getRecords().stream()
            .map(OperationLogService::toVO)
            .toList();
        return PageResult.of(records, result.getTotal(), safePage, safeSize);
    }

    private static OperationLogVO toVO(OperationLog log) {
        return new OperationLogVO(log.getId(), log.getUserId(), log.getUsername(), log.getModule(),
            log.getAction(), log.getHttpMethod(), log.getUri(), log.getParams(), log.getSuccess(),
            log.getStatusCode(), log.getErrorMessage(), log.getClientIp(), log.getUserAgent(),
            log.getDurationMs(), log.getTraceId(), log.getCreatedAt());
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
