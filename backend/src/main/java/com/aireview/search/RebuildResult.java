package com.aireview.search;

/** 全文搜索重建结果：成功 upsert 的笔记数与清理的孤儿文档数。 */
public record RebuildResult(long upserted, long orphaned) {
}
