-- ---------------------------------------------------------------------
-- 增量脚本：t_merchant 增加申请人用户 ID
--
-- 背景：原设计中「商家入驻审核通过」只更新 t_merchant.audit_status，
--       不回写 t_user.role / merchant_id，导致审核通过的用户仍然是普通用户，
--       无法进入商家后台。修复需要知道「这条入驻申请是谁提交的」，
--       因此补一列 applicant_user_id 在申请时就固化申请人身份。
--
-- 说明：本脚本可重复执行（先判断列是否存在）。全新部署时 02-schema-venue.sql
--       已包含该列，无需再跑本脚本。
-- 执行：mysql -uroot -p123456 --default-character-set=utf8mb4 < 05-alter-merchant-applicant.sql
-- ---------------------------------------------------------------------

USE leisure_venue;

SET @col_exists := (
    SELECT COUNT(*)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = 'leisure_venue'
      AND TABLE_NAME = 't_merchant'
      AND COLUMN_NAME = 'applicant_user_id'
);

SET @ddl := IF(@col_exists = 0,
    'ALTER TABLE t_merchant ADD COLUMN applicant_user_id BIGINT UNSIGNED DEFAULT NULL COMMENT ''申请人用户ID'' AFTER description',
    'SELECT ''column applicant_user_id already exists'' AS msg');

PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @idx_exists := (
    SELECT COUNT(*)
    FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = 'leisure_venue'
      AND TABLE_NAME = 't_merchant'
      AND INDEX_NAME = 'idx_applicant'
);

SET @ddl2 := IF(@idx_exists = 0,
    'ALTER TABLE t_merchant ADD KEY idx_applicant (applicant_user_id)',
    'SELECT ''index idx_applicant already exists'' AS msg');

PREPARE stmt2 FROM @ddl2;
EXECUTE stmt2;
DEALLOCATE PREPARE stmt2;

-- 回填：演示数据里 id=1/2 的商家由 1002 账号持有，id=3 的待审核商家暂无申请人
UPDATE t_merchant SET applicant_user_id = 1002 WHERE id IN (1, 2) AND applicant_user_id IS NULL;

SELECT id, merchant_name, audit_status, applicant_user_id FROM t_merchant ORDER BY id;
