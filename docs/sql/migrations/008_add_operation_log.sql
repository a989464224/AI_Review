-- 操作日志模块：新增操作日志表（也已同步到 docs/sql/schema.sql）
-- 用法：mysql -uroot -p memo < docs/sql/migrations/008_add_operation_log.sql
-- 幂等：重复执行不会报错，也不会改动已有行。

CREATE TABLE IF NOT EXISTS `sys_operation_log` (
  `id`            BIGINT       NOT NULL AUTO_INCREMENT,
  `user_id`       BIGINT       DEFAULT NULL COMMENT '操作人 ID，匿名/系统操作为空',
  `username`      VARCHAR(64)  DEFAULT NULL COMMENT '操作人用户名快照',
  `module`        VARCHAR(64)  NOT NULL COMMENT '业务模块，如「笔记」「成员管理」',
  `action`        VARCHAR(64)  NOT NULL COMMENT '操作动作，如「新建」「删除」',
  `http_method`   VARCHAR(10)  NOT NULL COMMENT 'HTTP 方法',
  `uri`           VARCHAR(512) NOT NULL COMMENT '请求路径',
  `params`        TEXT         COMMENT '请求参数（脱敏、截断后的 JSON）',
  `success`       TINYINT      NOT NULL DEFAULT 1 COMMENT '1 成功 0 失败',
  `status_code`   INT          DEFAULT NULL COMMENT 'HTTP 状态码',
  `error_message` VARCHAR(512) DEFAULT NULL COMMENT '失败原因（脱敏后）',
  `client_ip`     VARCHAR(64)  DEFAULT NULL COMMENT '客户端 IP',
  `user_agent`    VARCHAR(512) DEFAULT NULL COMMENT 'User-Agent',
  `duration_ms`   BIGINT       NOT NULL DEFAULT 0 COMMENT '耗时（毫秒）',
  `trace_id`      VARCHAR(64)  DEFAULT NULL COMMENT '链路 traceId，可与运行日志对照',
  `created_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_op_user_created` (`user_id`, `created_at`),
  KEY `idx_op_module_created` (`module`, `created_at`),
  KEY `idx_op_created` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='操作日志';
