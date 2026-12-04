package com.aireview.controller;

import com.aireview.common.Result;
import com.aireview.search.NoteSearchService;
import com.aireview.search.RebuildResult;
import com.aireview.security.RequireRole;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 运维入口：重建笔记全文搜索索引（MySQL → ES）。
 * 与单笔记 POST /api/notes/{id}/reindex（Milvus 手动索引）命名与语义均不同。
 * 仅实例管理员可调用，复用 {@link RequireRole} 拦截器鉴权。
 */
@RestController
@RequestMapping("/api/admin/notes/search")
public class NoteSearchAdminController {

    private final NoteSearchService noteSearchService;

    public NoteSearchAdminController(NoteSearchService noteSearchService) {
        this.noteSearchService = noteSearchService;
    }

    @PostMapping("/rebuild")
    @RequireRole("ROLE_ADMIN")
    public Result<RebuildResult> rebuild() {
        return Result.ok(noteSearchService.rebuildAll());
    }
}
