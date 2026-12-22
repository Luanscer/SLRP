-- ---------------------------------------------------------------------
-- 增量脚本：t_merchant 增加「申请人角色绑定状态」字段（角色升级失败可补偿）
--
-- 背景：入驻审核通过后要调 user-service 把申请人升级为 MERCHANT。审核结果已经落库，
--       不能因为 user-service 抖动整体回滚；原实现绑定失败只记 warn，无任何补偿，
--       结果商家记录已通过、用户收到「审核通过」消息却仍是 USER，进不了商家后台。
-- 方案：t_merchant 增加 role_bound（0 未绑定 / 1 已绑定）与 role_bind_time。
--       审核通过时先置 0，绑定成功（或确认申请人已注销无需绑定）再置 1；
--       定时任务 MerchantRoleTask 每分钟扫描 audit_status=1 且 role_bound=0 的商家重试。
-- 说明：本脚本可重复执行（先判断列是否存在）。全新部署时 02-schema-venue.sql
--       已包含这两个字段，无需再跑本脚本。
--       历史已通过的商家直接回填 role_bound=1（它们审核时已绑定过）。
-- 执行：mysql -uroot -p123456 --default-character-set=utf8mb4 < 09-alter-merchant-role-bound.sql
-- ---------------------------------------------------------------------

USE leisure_venue;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = 'leisure_venue' AND TABLE_NAME = 't_merchant' AND COLUMN_NAME = 'role_bound');
SET @ddl := IF(@c = 0,
    'ALTER TABLE t_merchant ADD COLUMN role_bound TINYINT NOT NULL DEFAULT 1 COMMENT ''审核通过后申请人角色是否已绑定 0否 1是'' AFTER audit_time',
    'SELECT ''column role_bound already exists'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = 'leisure_venue' AND TABLE_NAME = 't_merchant' AND COLUMN_NAME = 'role_bind_time');
SET @ddl := IF(@c = 0,
    'ALTER TABLE t_merchant ADD COLUMN role_bind_time DATETIME DEFAULT NULL COMMENT ''角色绑定成功时间'' AFTER role_bound',
    'SELECT ''column role_bind_time already exists'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 历史已通过审核的商家视为已绑定（默认值是 1，待审核/已驳回的不受影响）
UPDATE t_merchant SET role_bound = 1 WHERE audit_status = 1 AND role_bound IS NULL;

SELECT id, merchant_name, audit_status, role_bound FROM t_merchant ORDER BY id;
