-- =====================================================================
--  线下休闲体验预约平台 - 场馆库 leisure_venue
--  核心：门店 -> 体验项目 -> 场次 三级结构
--  场次级库存是本平台区别于电商的关键：库存挂在 t_session 上，按"某天某时段"独立计数。
-- =====================================================================

DROP DATABASE IF EXISTS leisure_venue;
CREATE DATABASE leisure_venue DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE leisure_venue;

-- ---------------------------------------------------------------------
-- 商家（入驻主体）
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS t_merchant;
CREATE TABLE t_merchant
(
    id             BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    merchant_name  VARCHAR(100)    NOT NULL COMMENT '商家名称',
    license_no     VARCHAR(50)              DEFAULT NULL COMMENT '营业执照号',
    contact_name   VARCHAR(50)     NOT NULL COMMENT '联系人',
    contact_phone  VARCHAR(20)     NOT NULL COMMENT '联系电话',
    email          VARCHAR(100)             DEFAULT NULL COMMENT '邮箱',
    logo           VARCHAR(255)             DEFAULT NULL COMMENT 'Logo',
    description    VARCHAR(500)             DEFAULT NULL COMMENT '商家简介',
    applicant_user_id BIGINT UNSIGNED       DEFAULT NULL COMMENT '申请人用户ID（审核通过后回写用户角色用）',
    audit_status   TINYINT         NOT NULL DEFAULT 0 COMMENT '审核状态 0待审核 1已通过 2已驳回',
    audit_remark   VARCHAR(255)             DEFAULT NULL COMMENT '审核意见',
    audit_time     DATETIME                 DEFAULT NULL COMMENT '审核时间',
    role_bound     TINYINT         NOT NULL DEFAULT 1 COMMENT '审核通过后申请人角色是否已绑定 0否 1是',
    role_bind_time DATETIME                 DEFAULT NULL COMMENT '角色绑定成功时间',
    status         TINYINT         NOT NULL DEFAULT 1 COMMENT '状态 0禁用 1正常',
    create_time    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted        TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除 0否 1是',
    PRIMARY KEY (id),
    KEY idx_audit_status (audit_status),
    KEY idx_applicant (applicant_user_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='商家表';

-- ---------------------------------------------------------------------
-- 品类字典
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS t_category;
CREATE TABLE t_category
(
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    name        VARCHAR(50)     NOT NULL COMMENT '品类名，如剧本杀',
    icon        VARCHAR(255)             DEFAULT NULL COMMENT '图标 URL',
    parent_id   BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '父品类，0 为顶级',
    sort        INT             NOT NULL DEFAULT 0 COMMENT '排序值，越小越前',
    status      TINYINT         NOT NULL DEFAULT 1 COMMENT '状态 0停用 1启用',
    create_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted     TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除 0否 1是',
    PRIMARY KEY (id),
    KEY idx_parent_sort (parent_id, sort)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='品类字典表';

-- ---------------------------------------------------------------------
-- 门店
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS t_venue;
CREATE TABLE t_venue
(
    id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    merchant_id   BIGINT UNSIGNED NOT NULL COMMENT '所属商家',
    venue_name    VARCHAR(100)    NOT NULL COMMENT '门店名称',
    address       VARCHAR(255)    NOT NULL COMMENT '详细地址',
    city          VARCHAR(50)     NOT NULL COMMENT '城市',
    district      VARCHAR(50)              DEFAULT NULL COMMENT '区县',
    latitude      DECIMAL(10, 7)           DEFAULT NULL COMMENT '纬度',
    longitude     DECIMAL(10, 7)           DEFAULT NULL COMMENT '经度',
    phone         VARCHAR(20)              DEFAULT NULL COMMENT '门店电话',
    cover_image   VARCHAR(255)             DEFAULT NULL COMMENT '封面图',
    images        VARCHAR(1000)            DEFAULT NULL COMMENT '门店图集，逗号分隔',
    description   TEXT                     DEFAULT NULL COMMENT '门店介绍',
    business_hours VARCHAR(100)            DEFAULT NULL COMMENT '营业时间，如 10:00-22:00',
    facilities    VARCHAR(500)             DEFAULT NULL COMMENT '设施标签，逗号分隔',
    rating        DECIMAL(3, 2)   NOT NULL DEFAULT 5.00 COMMENT '综合评分',
    review_count  INT             NOT NULL DEFAULT 0 COMMENT '评价数',
    order_count   INT             NOT NULL DEFAULT 0 COMMENT '累计成交单数',
    status        TINYINT         NOT NULL DEFAULT 0 COMMENT '状态 0待上架 1营业中 2已下线',
    create_time   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted       TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除 0否 1是',
    PRIMARY KEY (id),
    KEY idx_merchant (merchant_id),
    KEY idx_city_status (city, status),
    KEY idx_geo (latitude, longitude)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='门店表';

-- ---------------------------------------------------------------------
-- 体验项目
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS t_activity;
CREATE TABLE t_activity
(
    id               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    venue_id         BIGINT UNSIGNED NOT NULL COMMENT '所属门店',
    category_id      BIGINT UNSIGNED NOT NULL COMMENT '品类',
    title            VARCHAR(100)    NOT NULL COMMENT '项目名称',
    subtitle         VARCHAR(200)             DEFAULT NULL COMMENT '副标题/一句话卖点',
    cover_image      VARCHAR(255)             DEFAULT NULL COMMENT '封面图',
    images           VARCHAR(1000)            DEFAULT NULL COMMENT '图集，逗号分隔',
    description      TEXT                     DEFAULT NULL COMMENT '项目详情（富文本）',
    highlights       VARCHAR(500)             DEFAULT NULL COMMENT '亮点标签，逗号分隔',
    duration_minutes INT             NOT NULL DEFAULT 120 COMMENT '体验时长（分钟）',
    min_people       INT             NOT NULL DEFAULT 1 COMMENT '最少成行人数',
    max_people       INT             NOT NULL DEFAULT 10 COMMENT '单场最大人数',
    price            DECIMAL(10, 2)  NOT NULL COMMENT '标准单价（场次可覆盖）',
    original_price   DECIMAL(10, 2)           DEFAULT NULL COMMENT '划线价',
    min_group_size   INT             NOT NULL DEFAULT 0 COMMENT '最低成团人数，0 表示不拼场',
    refund_rule_id   BIGINT UNSIGNED          DEFAULT NULL COMMENT '关联退改规则，NULL 用默认规则',
    advance_hours    INT             NOT NULL DEFAULT 0 COMMENT '需提前预约小时数',
    rating           DECIMAL(3, 2)   NOT NULL DEFAULT 5.00 COMMENT '评分',
    review_count     INT             NOT NULL DEFAULT 0 COMMENT '评价数',
    sold_count       INT             NOT NULL DEFAULT 0 COMMENT '已售份数',
    status           TINYINT         NOT NULL DEFAULT 0 COMMENT '状态 0待上架 1已上架 2已下架',
    create_time      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted          TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除 0否 1是',
    PRIMARY KEY (id),
    KEY idx_venue_status (venue_id, status),
    KEY idx_category_status (category_id, status),
    KEY idx_sold (sold_count)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='体验项目表';

-- ---------------------------------------------------------------------
-- 项目图集（与 t_activity.images 冗余并存：images 用于列表快速展示，
-- 本表用于详情页排序与逐张管理）
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS t_activity_image;
CREATE TABLE t_activity_image
(
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    activity_id BIGINT UNSIGNED NOT NULL COMMENT '项目 ID',
    url         VARCHAR(255)    NOT NULL COMMENT '图片地址',
    sort        INT             NOT NULL DEFAULT 0 COMMENT '排序',
    create_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted     TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除 0否 1是',
    PRIMARY KEY (id),
    KEY idx_activity_sort (activity_id, sort)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='项目图集表';

-- ---------------------------------------------------------------------
-- 场次（库存的核心载体）
--   remaining_seats 通过单条条件更新原子扣减：
--   UPDATE t_session SET remaining_seats = remaining_seats - n
--    WHERE id = ? AND remaining_seats >= n
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS t_session;
CREATE TABLE t_session
(
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    activity_id     BIGINT UNSIGNED NOT NULL COMMENT '项目 ID',
    venue_id        BIGINT UNSIGNED NOT NULL COMMENT '门店 ID（冗余，便于按门店查场次）',
    session_date    DATE            NOT NULL COMMENT '场次日期',
    start_time      TIME            NOT NULL COMMENT '开始时间',
    end_time        TIME            NOT NULL COMMENT '结束时间',
    total_seats     INT             NOT NULL COMMENT '总名额',
    remaining_seats INT             NOT NULL COMMENT '剩余名额',
    price           DECIMAL(10, 2)  NOT NULL COMMENT '本场次单价（黄金时段可上浮）',
    min_group_size  INT             NOT NULL DEFAULT 0 COMMENT '最低成团人数，0 不拼场',
    booked_seats    INT             NOT NULL DEFAULT 0 COMMENT '已预约名额（含未支付，用于成团判定）',
    verified_seats  INT             NOT NULL DEFAULT 0 COMMENT '已核销名额',
    status          TINYINT         NOT NULL DEFAULT 1 COMMENT '状态 1开放 2已满 3停止 4已结束',
    remark          VARCHAR(255)             DEFAULT NULL COMMENT '场次备注',
    version         INT             NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    create_time     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted         TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除 0否 1是',
    PRIMARY KEY (id),
    UNIQUE KEY uk_activity_date_start (activity_id, session_date, start_time),
    KEY idx_venue_date (venue_id, session_date),
    KEY idx_date_status (session_date, status)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='场次表';

-- ---------------------------------------------------------------------
-- 场次周模板：商家按"每周几 + 时段"配置，定时任务/手动触发批量生成未来 N 天场次
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS t_session_template;
CREATE TABLE t_session_template
(
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    activity_id     BIGINT UNSIGNED NOT NULL COMMENT '项目 ID',
    venue_id        BIGINT UNSIGNED NOT NULL COMMENT '门店 ID',
    day_of_week     TINYINT         NOT NULL COMMENT '星期几 1-7（1=周一）',
    start_time      TIME            NOT NULL COMMENT '开始时间',
    end_time        TIME            NOT NULL COMMENT '结束时间',
    total_seats     INT             NOT NULL COMMENT '每场名额',
    price           DECIMAL(10, 2)  NOT NULL COMMENT '价格',
    min_group_size  INT             NOT NULL DEFAULT 0 COMMENT '最低成团人数',
    status          TINYINT         NOT NULL DEFAULT 1 COMMENT '状态 0停用 1启用',
    create_time     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted         TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除 0否 1是',
    PRIMARY KEY (id),
    KEY idx_activity_dow (activity_id, day_of_week)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='场次周模板表';

-- ---------------------------------------------------------------------
-- 阶梯退改规则（配置化，不硬编码）
--   语义：距开场还有 min_hours_before 小时以上、且不足 max_hours_before 小时时，
--         退款扣费比例为 fee_rate。
--   例：min=24,max=99999,fee=0.00 -> 提前 24 小时以上免费退
--       min=2, max=24,    fee=0.30 -> 提前 2~24 小时退，扣 30%
--       min=0, max=2,     fee=1.00 -> 开场前 2 小时内不可退
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS t_refund_rule;
CREATE TABLE t_refund_rule
(
    id               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    rule_name        VARCHAR(100)    NOT NULL COMMENT '规则名称',
    venue_id         BIGINT UNSIGNED          DEFAULT NULL COMMENT '适用门店，NULL 为平台默认',
    activity_id      BIGINT UNSIGNED          DEFAULT NULL COMMENT '适用项目，NULL 为该门店通用',
    min_hours_before INT             NOT NULL COMMENT '区间下界（小时，含）',
    max_hours_before INT             NOT NULL COMMENT '区间上界（小时，不含）',
    fee_rate         DECIMAL(4, 2)   NOT NULL COMMENT '扣费比例 0.00~1.00',
    status           TINYINT         NOT NULL DEFAULT 1 COMMENT '状态 0停用 1启用',
    create_time      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted          TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除 0否 1是',
    PRIMARY KEY (id),
    KEY idx_scope (venue_id, activity_id, status)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='阶梯退改规则表';
