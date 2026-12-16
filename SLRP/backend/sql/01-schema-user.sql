-- =====================================================================
--  线下休闲体验预约平台 - 用户库 leisure_user
--  字符集 utf8mb4 / 引擎 InnoDB
--  说明：订单表冗余了门店名、项目名、场次信息，因此本库不存业务主体数据，
--        仅保存账号、会员、优惠券、收藏与足迹。
-- =====================================================================

DROP DATABASE IF EXISTS leisure_user;
CREATE DATABASE leisure_user DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE leisure_user;

-- ---------------------------------------------------------------------
-- 用户表
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS t_user;
CREATE TABLE t_user
(
    id           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    phone        VARCHAR(20)     NOT NULL COMMENT '手机号（登录账号）',
    password     VARCHAR(100)    NOT NULL COMMENT '密码（BCrypt 散列）',
    username     VARCHAR(50)     NOT NULL COMMENT '昵称',
    avatar       VARCHAR(255)             DEFAULT NULL COMMENT '头像 URL',
    real_name    VARCHAR(50)              DEFAULT NULL COMMENT '真实姓名',
    gender       TINYINT         NOT NULL DEFAULT 0 COMMENT '性别 0未知 1男 2女',
    birthday     DATE                     DEFAULT NULL COMMENT '生日',
    role         VARCHAR(20)     NOT NULL DEFAULT 'USER' COMMENT '角色 USER/MERCHANT/ADMIN',
    merchant_id  BIGINT UNSIGNED          DEFAULT NULL COMMENT '所属商家 ID（role=MERCHANT 时有效）',
    status       TINYINT         NOT NULL DEFAULT 1 COMMENT '状态 0禁用 1正常',
    token_version INT            NOT NULL DEFAULT 0 COMMENT '令牌版本号（停用/改密/注销时自增，旧 JWT 即时失效）',
    last_login   DATETIME                 DEFAULT NULL COMMENT '最后登录时间',
    create_time  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted      TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除 0否 1是',
    PRIMARY KEY (id),
    UNIQUE KEY uk_phone (phone),
    KEY idx_merchant (merchant_id),
    KEY idx_create_time (create_time)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='用户表';

-- ---------------------------------------------------------------------
-- 会员表：与 t_user 一对一，记录等级与成长值
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS t_member;
CREATE TABLE t_member
(
    id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id       BIGINT UNSIGNED NOT NULL COMMENT '用户 ID',
    level         TINYINT         NOT NULL DEFAULT 0 COMMENT '等级 0普通 1银卡 2金卡 3黑卡',
    growth        INT             NOT NULL DEFAULT 0 COMMENT '成长值',
    total_consume DECIMAL(10, 2)  NOT NULL DEFAULT 0.00 COMMENT '累计消费金额',
    order_count   INT             NOT NULL DEFAULT 0 COMMENT '累计完成订单数',
    discount      DECIMAL(4, 2)   NOT NULL DEFAULT 1.00 COMMENT '会员折扣率 1.00 表示无折扣',
    create_time   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted       TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除 0否 1是',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_id (user_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='会员信息表';

-- ---------------------------------------------------------------------
-- 优惠券模板
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS t_coupon;
CREATE TABLE t_coupon
(
    id             BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    title          VARCHAR(100)    NOT NULL COMMENT '券名称',
    type           TINYINT         NOT NULL DEFAULT 1 COMMENT '类型 1满减 2折扣',
    threshold      DECIMAL(10, 2)  NOT NULL DEFAULT 0.00 COMMENT '使用门槛金额，0 表示无门槛',
    value          DECIMAL(10, 2)  NOT NULL COMMENT '满减面额；折扣时为折扣率如 0.85',
    total_count    INT             NOT NULL DEFAULT 0 COMMENT '发行总量，0 表示不限',
    remain_count   INT             NOT NULL DEFAULT 0 COMMENT '剩余数量',
    limit_per_user INT             NOT NULL DEFAULT 1 COMMENT '每人限领张数',
    limit_venue_id BIGINT UNSIGNED          DEFAULT NULL COMMENT '限定门店，NULL 表示全平台通用',
    start_time     DATETIME        NOT NULL COMMENT '生效时间',
    end_time       DATETIME        NOT NULL COMMENT '失效时间',
    status         TINYINT         NOT NULL DEFAULT 1 COMMENT '状态 0停用 1启用',
    remark         VARCHAR(255)             DEFAULT NULL COMMENT '使用说明',
    version        INT             NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    create_time    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted        TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除 0否 1是',
    PRIMARY KEY (id),
    KEY idx_status_time (status, start_time, end_time)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='优惠券模板表';

-- ---------------------------------------------------------------------
-- 用户已领优惠券
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS t_user_coupon;
CREATE TABLE t_user_coupon
(
    id         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id    BIGINT UNSIGNED NOT NULL COMMENT '用户 ID',
    coupon_id  BIGINT UNSIGNED NOT NULL COMMENT '券模板 ID',
    status     TINYINT         NOT NULL DEFAULT 0 COMMENT '状态 0未使用 1已使用 2已过期',
    order_no   VARCHAR(32)              DEFAULT NULL COMMENT '使用于哪笔订单',
    used_time  DATETIME                 DEFAULT NULL COMMENT '使用时间',
    start_time DATETIME        NOT NULL COMMENT '生效时间（领取时从模板冗余，便于查询）',
    end_time   DATETIME        NOT NULL COMMENT '失效时间',
    create_time DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '领取时间',
    update_time DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted    TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除 0否 1是',
    PRIMARY KEY (id),
    KEY idx_user_status (user_id, status),
    KEY idx_order_no (order_no)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='用户优惠券表';

-- ---------------------------------------------------------------------
-- 收藏
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS t_favorite;
CREATE TABLE t_favorite
(
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id     BIGINT UNSIGNED NOT NULL COMMENT '用户 ID',
    activity_id BIGINT UNSIGNED NOT NULL COMMENT '体验项目 ID',
    create_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '收藏时间',
    update_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted     TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除 0否 1是',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_activity (user_id, activity_id),
    KEY idx_activity (activity_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='收藏表';

-- ---------------------------------------------------------------------
-- 浏览足迹
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS t_browse_history;
CREATE TABLE t_browse_history
(
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id     BIGINT UNSIGNED NOT NULL COMMENT '用户 ID',
    activity_id BIGINT UNSIGNED NOT NULL COMMENT '体验项目 ID',
    venue_id    BIGINT UNSIGNED          DEFAULT NULL COMMENT '门店 ID',
    browse_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '浏览时间',
    create_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted     TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除 0否 1是',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_activity (user_id, activity_id),
    KEY idx_user_time (user_id, browse_time)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='浏览足迹表';

-- ---------------------------------------------------------------------
-- 站内消息
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS t_notification;
CREATE TABLE t_notification
(
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id     BIGINT UNSIGNED NOT NULL COMMENT '接收用户 ID',
    type        VARCHAR(32)     NOT NULL DEFAULT 'SYSTEM' COMMENT '类型：SYSTEM 系统通知 / SALE 开售提醒',
    title       VARCHAR(100)    NOT NULL COMMENT '标题',
    content     VARCHAR(500)    NOT NULL DEFAULT '' COMMENT '正文',
    link        VARCHAR(255)    NOT NULL DEFAULT '' COMMENT '点击跳转的前端路由',
    biz_id      BIGINT UNSIGNED          DEFAULT NULL COMMENT '业务 ID（如活动 ID）',
    read_flag   TINYINT         NOT NULL DEFAULT 0 COMMENT '是否已读 0否 1是',
    read_time   DATETIME                 DEFAULT NULL COMMENT '已读时间',
    create_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted     TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除 0否 1是',
    PRIMARY KEY (id),
    KEY idx_user_read (user_id, read_flag, deleted),
    KEY idx_user_time (user_id, create_time)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='站内消息表';

-- ---------------------------------------------------------------------
-- 开售提醒订阅
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS t_sale_reminder;
CREATE TABLE t_sale_reminder
(
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id     BIGINT UNSIGNED NOT NULL COMMENT '订阅用户 ID',
    activity_id BIGINT UNSIGNED NOT NULL COMMENT '体验项目 ID',
    remind_date DATE            NOT NULL COMMENT '要提醒的日期（该日期的场次开始可订时提醒）',
    notified    TINYINT         NOT NULL DEFAULT 0 COMMENT '是否已发送提醒 0否 1是',
    notify_time DATETIME                 DEFAULT NULL COMMENT '提醒发送时间',
    create_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '订阅时间',
    update_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted     TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除 0否 1是',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_activity_date (user_id, activity_id, remind_date),
    KEY idx_date_notified (remind_date, notified, deleted)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='开售提醒订阅表';
