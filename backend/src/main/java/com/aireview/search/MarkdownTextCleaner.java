package com.aireview.search;

/** 保留 Markdown 中的可见文字，去掉常见格式标记。 */
public final class MarkdownTextCleaner {
    private MarkdownTextCleaner() { }
    public static String clean(String markdown) {
        if (markdown == null) return "";
        return markdown.replaceAll("```", " ")
            .replaceAll("!\\[([^]]*)\\]\\([^)]*\\)", "$1")
            .replaceAll("\\[([^]]+)\\]\\([^)]*\\)", "$1")
            .replaceAll("[#*_>`~]", " ")
            .replaceAll("\\s+", " ").trim();
    }
}
