package com.aireview.dto;

import java.time.LocalDateTime;
import lombok.Data;

/** 大屏聚合行：某用户的 Token 汇总。 */
@Data
public class DashboardUserUsageRow {
    private Long userId;
    private Long tokens;
    private Long calls;
    private LocalDateTime lastActiveAt;
}
