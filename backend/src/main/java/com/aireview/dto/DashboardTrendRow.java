package com.aireview.dto;

import lombok.Data;

/** 大屏聚合行：某个时间桶（天/周/月）的 Token 汇总。 */
@Data
public class DashboardTrendRow {
    /** 天：2026-12-09；周：ISO 周一日期；月：2026-12。 */
    private String bucket;
    private Long tokens;
    private Long calls;
}
