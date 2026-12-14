package com.aireview.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 操作审计日志：记录谁在什么时间做了什么操作、结果如何。
 *
 * <p>由 {@code OperationLogAspect} 在标注了 {@code @OperationLog} 的接口执行完后写入，
 * 与 {@code sys_login_log}（登录审计）互补。参数已脱敏并截断，不保存明文口令 / Token。
 */
@Data
@TableName("sys_operation_log")
public class OperationLog {
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 操作人 ID，匿名或系统操作为空。 */
    private Long userId;

    /** 操作人用户名快照，避免用户改名后历史日志对不上。 */
    private String username;

    /** 业务模块，如「笔记」「成员管理」。 */
    private String module;

    /** 操作动作，如「新建笔记」「删除成员」。 */
    private String action;

    private String httpMethod;

    private String uri;

    /** 请求参数（脱敏、截断后的 JSON）。 */
    private String params;

    /** true 成功 / false 失败。 */
    private Boolean success;

    private Integer statusCode;

    private String errorMessage;

    private String clientIp;

    private String userAgent;

    private Long durationMs;

    /** 与运行日志同一条链路的 traceId。 */
    private String traceId;

    private LocalDateTime createdAt;
}
