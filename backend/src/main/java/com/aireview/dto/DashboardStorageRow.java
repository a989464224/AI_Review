package com.aireview.dto;

import lombok.Data;

/** 大屏聚合行：某用户的存储占用（附件 + 文档 + 笔记正文）。 */
@Data
public class DashboardStorageRow {
    private Long userId;
    private Long bytes;
}
