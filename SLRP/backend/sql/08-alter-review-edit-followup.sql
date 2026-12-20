-- ---------------------------------------------------------------------
-- 增量脚本：t_review 增加「修改评价 / 追评」字段
--
-- 背景：原评价表只有一次性提交字段，用户写错、补充感受都无处可改，
--       「我的评价」只能只读展示，属于真实缺口。
-- 方案：rating/content/images/anonymous 允许在 30 天内修改（最多 3 次），
--       另外允许对已发布的评价追加一次追评（follow_up 系列字段）。
--       修改后评分变化会通过本地消息通知场馆服务按差值校准项目均分。
-- 说明：本脚本可重复执行（先判断列是否存在）。全新部署时 03-schema-order.sql
--       已包含这些列，无需再跑本脚本。
-- 执行：mysql -uroot -p123456 --default-character-set=utf8mb4 < 08-alter-review-edit-followup.sql
-- ---------------------------------------------------------------------

USE leisure_order;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = 'leisure_order' AND TABLE_NAME = 't_review' AND COLUMN_NAME = 'edit_count');
SET @ddl := IF(@c = 0,
    'ALTER TABLE t_review ADD COLUMN edit_count INT NOT NULL DEFAULT 0 COMMENT ''修改次数'' AFTER status',
    'SELECT ''column edit_count already exists'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = 'leisure_order' AND TABLE_NAME = 't_review' AND COLUMN_NAME = 'last_edit_time');
SET @ddl := IF(@c = 0,
    'ALTER TABLE t_review ADD COLUMN last_edit_time DATETIME DEFAULT NULL COMMENT ''最近修改时间'' AFTER edit_count',
    'SELECT ''column last_edit_time already exists'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = 'leisure_order' AND TABLE_NAME = 't_review' AND COLUMN_NAME = 'follow_up');
SET @ddl := IF(@c = 0,
    'ALTER TABLE t_review ADD COLUMN follow_up VARCHAR(1000) DEFAULT NULL COMMENT ''追评内容'' AFTER last_edit_time',
    'SELECT ''column follow_up already exists'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = 'leisure_order' AND TABLE_NAME = 't_review' AND COLUMN_NAME = 'follow_up_images');
SET @ddl := IF(@c = 0,
    'ALTER TABLE t_review ADD COLUMN follow_up_images VARCHAR(1000) DEFAULT NULL COMMENT ''追评晒图，逗号分隔'' AFTER follow_up',
    'SELECT ''column follow_up_images already exists'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @c := (SELECT COUNT(*) FROM information_schema.COLUMNS
           WHERE TABLE_SCHEMA = 'leisure_order' AND TABLE_NAME = 't_review' AND COLUMN_NAME = 'follow_up_time');
SET @ddl := IF(@c = 0,
    'ALTER TABLE t_review ADD COLUMN follow_up_time DATETIME DEFAULT NULL COMMENT ''追评时间'' AFTER follow_up_images',
    'SELECT ''column follow_up_time already exists'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SELECT id, order_id, rating, edit_count, last_edit_time, follow_up_time FROM t_review ORDER BY id DESC LIMIT 5;
