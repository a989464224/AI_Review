-- 既有实例升级：为笔记与文档表补充索引失败原因、重试次数字段
-- schema.sql 已包含这两列，全新库无需执行本脚本。
-- 未执行时，笔记列表/文档列表会报 Unknown column 'index_error' in 'field list' → 500「服务器内部错误」。
-- 用法：mysql -uroot -p memo < docs/sql/migrations/004_add_index_error_and_retry_count.sql
-- 注意：本脚本不是幂等的；已补列的实例请勿重复执行。

ALTER TABLE `note`
  ADD COLUMN `index_error` VARCHAR(500) DEFAULT NULL COMMENT '最近一次索引失败原因' AFTER `index_status`,
  ADD COLUMN `retry_count` INT NOT NULL DEFAULT 0 COMMENT '索引重试次数' AFTER `index_error`;

ALTER TABLE `document`
  ADD COLUMN `index_error` VARCHAR(500) DEFAULT NULL COMMENT '最近一次索引失败原因' AFTER `index_status`,
  ADD COLUMN `retry_count` INT NOT NULL DEFAULT 0 COMMENT '索引重试次数' AFTER `index_error`;
