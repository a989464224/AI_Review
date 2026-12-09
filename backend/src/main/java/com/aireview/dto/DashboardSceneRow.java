package com.aireview.dto;

import lombok.Data;

/** 大屏聚合行：某场景（CHAT/RAG/TEST）的 Token 汇总。 */
@Data
public class DashboardSceneRow {
    private String scene;
    private Long tokens;
    private Long calls;
}
