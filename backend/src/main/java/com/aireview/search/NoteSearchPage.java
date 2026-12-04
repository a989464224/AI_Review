package com.aireview.search;

import java.util.List;
import java.util.Map;

/** 搜索结果：命中 noteId 顺序、总命中数、以及各笔记的高亮片段（已 HTML 转义，仅保留 &lt;mark&gt;）。 */
public record NoteSearchPage(List<Long> noteIds, long total, Map<Long, String> highlights) {
}
