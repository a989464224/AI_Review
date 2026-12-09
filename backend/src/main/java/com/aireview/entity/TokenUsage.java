package com.aireview.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * Token 用量明细：每次文本模型调用落一条，供数字大屏按月/按天/按用户聚合。
 *
 * <p>只记录真实调用；{@code source=DEMO} 的行由演示数据脚本写入，便于一键清理。
 */
@Data
@TableName("token_usage")
public class TokenUsage {
    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    /** CHAT 普通聊天 / RAG 知识库问答 / TEST 连通性测试。 */
    private String scene;

    private String model;

    private Integer promptTokens;

    private Integer completionTokens;

    private Integer totalTokens;

    /** REAL 真实调用 / DEMO 演示数据。 */
    private String source;

    private LocalDateTime createdAt;
}
