-- ---------------------------------------------------------------------
-- 增量脚本：t_user 增加 token_version（令牌版本号，用于吊销已签发的 JWT）
--
-- 背景：JWT 是无状态的，签发后 7 天内一直有效。账号被停用 / 修改密码 /
--       注销 / 绑定商家身份时，若不吊销已签发的令牌，旧令牌仍可继续访问。
-- 方案：t_user.token_version 记录当前版本，网关校验 JWT 里的 ver claim
--       与该值（缓存于 Redis slrp:auth:ver:{userId}）是否一致；任何需要
--       让旧令牌失效的操作都执行 token_version = token_version + 1 并刷新缓存。
-- 说明：本脚本可重复执行（先判断列是否存在）。全新部署时 01-schema-user.sql
--       已包含该列，无需再跑本脚本。
-- 执行：mysql -uroot -p123456 --default-character-set=utf8mb4 < 06-alter-token-version.sql
-- ---------------------------------------------------------------------

USE leisure_user;

SET @col_exists := (
    SELECT COUNT(*)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = 'leisure_user'
      AND TABLE_NAME = 't_user'
      AND COLUMN_NAME = 'token_version'
);

SET @ddl := IF(@col_exists = 0,
    'ALTER TABLE t_user ADD COLUMN token_version INT NOT NULL DEFAULT 0 COMMENT ''令牌版本号（吊销用）'' AFTER status',
    'SELECT ''column token_version already exists'' AS msg');

PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SELECT id, phone, username, status, token_version FROM t_user ORDER BY id;
