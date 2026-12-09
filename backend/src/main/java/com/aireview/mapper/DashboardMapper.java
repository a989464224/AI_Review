package com.aireview.mapper;

import com.aireview.dto.DashboardSceneRow;
import com.aireview.dto.DashboardStorageRow;
import com.aireview.dto.DashboardTrendRow;
import com.aireview.dto.DashboardUserUsageRow;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 数字大屏聚合查询：只做 GROUP BY，不返回明细，避免大屏把明细表扫进内存。 */
@Mapper
public interface DashboardMapper {

    /** 按用户汇总 Token 用量（可限定起始时间）。 */
    List<DashboardUserUsageRow> sumTokensByUser(@Param("from") LocalDateTime from);

    /** 按用户汇总存储占用：附件 + 文档 + 笔记正文。 */
    List<DashboardStorageRow> sumStorageByUser();

    /** 按天汇总 Token（bucket = yyyy-MM-dd）。 */
    List<DashboardTrendRow> trendByDay(@Param("from") LocalDateTime from, @Param("userId") Long userId);

    /** 按周汇总（bucket = 该周周一 yyyy-MM-dd）。 */
    List<DashboardTrendRow> trendByWeek(@Param("from") LocalDateTime from, @Param("userId") Long userId);

    /** 按月汇总（bucket = yyyy-MM）。 */
    List<DashboardTrendRow> trendByMonth(@Param("from") LocalDateTime from, @Param("userId") Long userId);

    /** 某用户的场景分布。 */
    List<DashboardSceneRow> sceneBreakdown(@Param("userId") Long userId);
}
