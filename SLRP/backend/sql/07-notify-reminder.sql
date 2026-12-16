-- ---------------------------------------------------------------------
-- 增量脚本：站内消息 + 开售提醒
--
-- t_notification：站内消息（系统通知 / 开售提醒等），用户在顶栏铃铛查看。
-- t_sale_reminder：开售提醒订阅，按「用户 + 项目 + 日期」唯一。
-- 说明：本脚本可重复执行（CREATE TABLE IF NOT EXISTS）。全新部署时
--       01-schema-user.sql 已包含这两张表，无需再跑本脚本。
-- 执行：mysql -uroot -p123456 --default-character-set=utf8mb4 < 07-notify-reminder.sql
-- ---------------------------------------------------------------------

USE leisure_user;

CREATE TABLE IF NOT EXISTS t_notification
(
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id     BIGINT UNSIGNED NOT NULL COMMENT '接收用户 ID',
    type        VARCHAR(32)     NOT NULL DEFAULT 'SYSTEM' COMMENT '类型：SYSTEM 系统通知 / SALE 开售提醒',
    title       VARCHAR(100)    NOT NULL COMMENT '标题',
    content     VARCHAR(500)    NOT NULL DEFAULT '' COMMENT '正文',
    link        VARCHAR(255)    NOT NULL DEFAULT '' COMMENT '点击跳转的前端路由',
    biz_id      BIGINT UNSIGNED DEFAULT NULL COMMENT '业务 ID（如活动 ID）',
    read_flag   TINYINT         NOT NULL DEFAULT 0 COMMENT '是否已读 0否 1是',
    read_time   DATETIME        DEFAULT NULL COMMENT '已读时间',
    create_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted     TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除 0否 1是',
    PRIMARY KEY (id),
    KEY idx_user_read (user_id, read_flag, deleted),
    KEY idx_user_time (user_id, create_time)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='站内消息表';

CREATE TABLE IF NOT EXISTS t_sale_reminder
(
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id     BIGINT UNSIGNED NOT NULL COMMENT '订阅用户 ID',
    activity_id BIGINT UNSIGNED NOT NULL COMMENT '体验项目 ID',
    remind_date DATE            NOT NULL COMMENT '要提醒的日期（该日期的场次开始可订时提醒）',
    notified    TINYINT         NOT NULL DEFAULT 0 COMMENT '是否已发送提醒 0否 1是',
    notify_time DATETIME        DEFAULT NULL COMMENT '提醒发送时间',
    create_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '订阅时间',
    update_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted     TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除 0否 1是',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_activity_date (user_id, activity_id, remind_date),
    KEY idx_date_notified (remind_date, notified, deleted)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='开售提醒订阅表';

SELECT COUNT(*) AS notification_rows FROM t_notification;
SELECT COUNT(*) AS reminder_rows FROM t_sale_reminder;
