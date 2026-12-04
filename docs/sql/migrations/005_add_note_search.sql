-- 既有实例升级：为笔记表补充全文搜索单调版本，并新增删除版本账本表
-- schema.sql 已包含 search_version 列与 note_tombstone 表，全新库无需执行本脚本。
-- 用法：mysql -uroot -p memo < docs/sql/migrations/005_add_note_search.sql
-- 注意：ALTER 部分不是幂等的，已补列的实例请勿重复执行。

ALTER TABLE `note`
  ADD COLUMN `search_version` BIGINT NOT NULL DEFAULT 1 COMMENT '全文搜索索引单调版本' AFTER `content_version`;

CREATE TABLE IF NOT EXISTS `note_tombstone` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `note_id` BIGINT NOT NULL,
  `search_version` BIGINT NOT NULL COMMENT '删除版本高水位',
  `deleted_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_note_tombstone_note` (`note_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='笔记搜索删除版本账本';
