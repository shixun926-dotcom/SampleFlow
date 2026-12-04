-- ================================================================
-- 迁移 02：扫码审计表 credential_id 允许 NULL
--
-- 背景：/api/credential/scan 在「凭证不存在」分支会记录一条 INVALID 日志，
--       此时没有对应的 credential 记录，credential_id 必然为 null。
--       原表 credential_id 为 NOT NULL，导致该次插入必然失败，
--       而 CredentialService.recordLog 用 try-catch 吞掉了异常，
--       结果是「扫码无效」完全不留痕，线上无法排查用户到底扫到了什么。
--
-- 影响：仅放宽约束，不改变已有数据；外键在 NULL 时不校验，语义正确。
-- 执行：mysql -uroot -p --default-character-set=utf8mb4 < migration_02_scan_log_nullable.sql
-- ================================================================

USE sampleflow;

ALTER TABLE qr_scan_log
    MODIFY COLUMN credential_id BIGINT NULL COMMENT '关联凭证ID；凭证不存在时为 NULL';

-- 校验：IS_NULLABLE 应为 YES
-- SELECT COLUMN_NAME, IS_NULLABLE FROM information_schema.columns
--  WHERE table_schema='sampleflow' AND table_name='qr_scan_log' AND column_name='credential_id';
