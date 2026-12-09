-- 006: 数字大屏所需的 Token 用量明细
--
-- 每次调用大模型（文本 / 嵌入）落一条，供仪表盘按用户、按天、按场景聚合。
-- source 区分真实调用与演示数据，便于演示后一键清理（DELETE ... WHERE source='DEMO'）。

CREATE TABLE IF NOT EXISTS `token_usage` (
  `id`                BIGINT       NOT NULL AUTO_INCREMENT,
  `user_id`           BIGINT       NOT NULL COMMENT '调用者用户 ID',
  `scene`             VARCHAR(32)  NOT NULL COMMENT 'CHAT 普通聊天 / RAG 知识库问答 / INDEX 索引嵌入 / TEST 连通性测试',
  `model`             VARCHAR(128) NOT NULL DEFAULT '' COMMENT '模型名',
  `prompt_tokens`     INT          NOT NULL DEFAULT 0 COMMENT '输入 token',
  `completion_tokens` INT          NOT NULL DEFAULT 0 COMMENT '输出 token',
  `total_tokens`      INT          NOT NULL DEFAULT 0 COMMENT '合计 token',
  `source`            VARCHAR(16)  NOT NULL DEFAULT 'REAL' COMMENT 'REAL 真实调用 / DEMO 演示数据',
  `created_at`        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_token_usage_user_time` (`user_id`, `created_at`),
  KEY `idx_token_usage_time` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Token 用量明细';
