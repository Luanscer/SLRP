-- =====================================================================
--  线下休闲体验预约平台 - 交易库 leisure_order
--  订单表冗余项目名/门店名/场次时间：跨服务查询代价高，且订单是"历史凭证"，
--  后续商家改名、项目下架都不应影响已成交订单的展示内容。
-- =====================================================================

DROP DATABASE IF EXISTS leisure_order;
CREATE DATABASE leisure_order DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE leisure_order;

-- ---------------------------------------------------------------------
-- 订单主表
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS t_order;
CREATE TABLE t_order
(
    id             BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    order_no       VARCHAR(32)     NOT NULL COMMENT '订单号',
    user_id        BIGINT UNSIGNED NOT NULL COMMENT '下单用户',
    venue_id       BIGINT UNSIGNED NOT NULL COMMENT '门店 ID',
    activity_id    BIGINT UNSIGNED NOT NULL COMMENT '项目 ID',
    session_id     BIGINT UNSIGNED NOT NULL COMMENT '场次 ID',

    /* 冗余快照，避免跨服务回查 */
    activity_title VARCHAR(100)    NOT NULL COMMENT '项目名称快照',
    activity_cover VARCHAR(255)             DEFAULT NULL COMMENT '项目封面快照',
    venue_name     VARCHAR(100)    NOT NULL COMMENT '门店名称快照',
    venue_address  VARCHAR(255)             DEFAULT NULL COMMENT '门店地址快照',
    session_date   DATE            NOT NULL COMMENT '场次日期',
    start_time     TIME            NOT NULL COMMENT '开始时间',
    end_time       TIME                     DEFAULT NULL COMMENT '结束时间',

    people_count   INT             NOT NULL COMMENT '预约人数',
    unit_price     DECIMAL(10, 2)  NOT NULL COMMENT '单价快照',
    total_amount   DECIMAL(10, 2)  NOT NULL COMMENT '订单原始金额 = unit_price * people_count',
    discount_amount DECIMAL(10, 2) NOT NULL DEFAULT 0.00 COMMENT '优惠金额',
    pay_amount     DECIMAL(10, 2)  NOT NULL COMMENT '实付金额 = total_amount - discount_amount',
    coupon_id      BIGINT UNSIGNED          DEFAULT NULL COMMENT '使用的用户券 ID',

    status         TINYINT         NOT NULL DEFAULT 0 COMMENT '状态 0待支付 1待使用 2已取消 3已完成 4已评价 5退款中 6已退款',

    contact_name   VARCHAR(50)     NOT NULL COMMENT '联系人',
    contact_phone  VARCHAR(20)     NOT NULL COMMENT '联系电话',
    remark         VARCHAR(255)             DEFAULT NULL COMMENT '用户备注',

    verify_code    VARCHAR(16)     NOT NULL COMMENT '核销码',
    verify_time    DATETIME                 DEFAULT NULL COMMENT '核销时间',
    verifier_id    BIGINT UNSIGNED          DEFAULT NULL COMMENT '核销操作人（商家用户 ID）',

    pay_time       DATETIME                 DEFAULT NULL COMMENT '支付时间',
    cancel_time    DATETIME                 DEFAULT NULL COMMENT '取消时间',
    cancel_reason  VARCHAR(255)             DEFAULT NULL COMMENT '取消原因',
    expire_time    DATETIME        NOT NULL COMMENT '支付截止时间（下单 +15 分钟）',
    finish_time    DATETIME                 DEFAULT NULL COMMENT '完成时间',

    create_time    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted        TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除 0否 1是',

    PRIMARY KEY (id),
    UNIQUE KEY uk_order_no (order_no),
    UNIQUE KEY uk_verify_code (verify_code),
    KEY idx_user_status (user_id, status),
    KEY idx_session (session_id),
    KEY idx_venue_status (venue_id, status),
    KEY idx_expire (status, expire_time),
    KEY idx_create_time (create_time)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='订单表';

-- ---------------------------------------------------------------------
-- 订单明细：本平台一笔订单通常一种票型，但为支持"成人票+儿童票"等扩展预留在表，
-- 当前实现写入一条聚合记录（便于统计单人成本）。
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS t_order_item;
CREATE TABLE t_order_item
(
    id           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    order_id     BIGINT UNSIGNED NOT NULL COMMENT '订单 ID',
    order_no     VARCHAR(32)     NOT NULL COMMENT '订单号（冗余便于查询）',
    activity_id  BIGINT UNSIGNED NOT NULL COMMENT '项目 ID',
    session_id   BIGINT UNSIGNED NOT NULL COMMENT '场次 ID',
    item_name    VARCHAR(100)    NOT NULL COMMENT '票型/项目名称',
    people_count INT             NOT NULL COMMENT '人数',
    unit_price   DECIMAL(10, 2)  NOT NULL COMMENT '单价',
    amount       DECIMAL(10, 2)  NOT NULL COMMENT '小计',
    create_time  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted      TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除 0否 1是',
    PRIMARY KEY (id),
    KEY idx_order_id (order_id),
    KEY idx_order_no (order_no)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='订单明细表';

-- ---------------------------------------------------------------------
-- 支付记录（模拟支付网关）
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS t_payment;
CREATE TABLE t_payment
(
    id           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    payment_no   VARCHAR(40)     NOT NULL COMMENT '支付流水号',
    order_id     BIGINT UNSIGNED NOT NULL COMMENT '订单 ID',
    order_no     VARCHAR(32)     NOT NULL COMMENT '订单号',
    user_id      BIGINT UNSIGNED NOT NULL COMMENT '付款用户',
    amount       DECIMAL(10, 2)  NOT NULL COMMENT '支付金额',
    channel      TINYINT         NOT NULL DEFAULT 1 COMMENT '渠道 1模拟支付 2余额（预留）',
    status       TINYINT         NOT NULL DEFAULT 0 COMMENT '状态 0待支付 1成功 2失败 3已退款',
    pay_time     DATETIME                 DEFAULT NULL COMMENT '支付完成时间',
    refund_time  DATETIME                 DEFAULT NULL COMMENT '退款时间',
    trade_no     VARCHAR(64)              DEFAULT NULL COMMENT '第三方交易号（模拟生成）',
    create_time  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted      TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除 0否 1是',
    PRIMARY KEY (id),
    UNIQUE KEY uk_payment_no (payment_no),
    KEY idx_order_no (order_no),
    KEY idx_user (user_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='支付记录表';

-- ---------------------------------------------------------------------
-- 退款申请
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS t_refund;
CREATE TABLE t_refund
(
    id             BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    refund_no      VARCHAR(40)     NOT NULL COMMENT '退款单号',
    order_id       BIGINT UNSIGNED NOT NULL COMMENT '订单 ID',
    order_no       VARCHAR(32)     NOT NULL COMMENT '订单号',
    user_id        BIGINT UNSIGNED NOT NULL COMMENT '申请用户',
    venue_id       BIGINT UNSIGNED NOT NULL COMMENT '门店 ID（商家审核）',
    refund_amount  DECIMAL(10, 2)  NOT NULL COMMENT '退款金额',
    fee_amount     DECIMAL(10, 2)  NOT NULL DEFAULT 0.00 COMMENT '扣除的违约金',
    reason         VARCHAR(255)    NOT NULL COMMENT '退款原因',
    rule_snapshot  VARCHAR(255)             DEFAULT NULL COMMENT '命中的退改规则快照，如"24小时内扣30%"',
    status         TINYINT         NOT NULL DEFAULT 0 COMMENT '状态 0待审核 1已通过 2已驳回',
    audit_user_id  BIGINT UNSIGNED          DEFAULT NULL COMMENT '审核人',
    audit_time     DATETIME                 DEFAULT NULL COMMENT '审核时间',
    audit_remark   VARCHAR(255)             DEFAULT NULL COMMENT '审核备注',
    refund_time    DATETIME                 DEFAULT NULL COMMENT '实际退款时间',
    create_time    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted        TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除 0否 1是',
    PRIMARY KEY (id),
    UNIQUE KEY uk_refund_no (refund_no),
    KEY idx_order_no (order_no),
    KEY idx_venue_status (venue_id, status)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='退款申请表';

-- ---------------------------------------------------------------------
-- 核销记录（审计用：谁在什么时候核销了哪张订单）
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS t_verify_record;
CREATE TABLE t_verify_record
(
    id           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    order_id     BIGINT UNSIGNED NOT NULL COMMENT '订单 ID',
    order_no     VARCHAR(32)     NOT NULL COMMENT '订单号',
    verify_code  VARCHAR(16)     NOT NULL COMMENT '核销码',
    session_id   BIGINT UNSIGNED NOT NULL COMMENT '场次 ID',
    venue_id     BIGINT UNSIGNED NOT NULL COMMENT '门店 ID',
    operator_id  BIGINT UNSIGNED NOT NULL COMMENT '操作人用户 ID',
    people_count INT             NOT NULL COMMENT '核销人数',
    verify_time  DATETIME        NOT NULL COMMENT '核销时间',
    create_time  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted      TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除 0否 1是',
    PRIMARY KEY (id),
    KEY idx_order_no (order_no),
    KEY idx_venue_time (venue_id, verify_time)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='核销记录表';

-- ---------------------------------------------------------------------
-- 评价
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS t_review;
CREATE TABLE t_review
(
    id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    order_id      BIGINT UNSIGNED NOT NULL COMMENT '订单 ID',
    order_no      VARCHAR(32)     NOT NULL COMMENT '订单号',
    user_id       BIGINT UNSIGNED NOT NULL COMMENT '评价用户',
    user_nickname VARCHAR(50)              DEFAULT NULL COMMENT '昵称快照',
    user_avatar   VARCHAR(255)             DEFAULT NULL COMMENT '头像快照',
    venue_id      BIGINT UNSIGNED NOT NULL COMMENT '门店 ID',
    activity_id   BIGINT UNSIGNED NOT NULL COMMENT '项目 ID',
    rating        TINYINT         NOT NULL COMMENT '评分 1-5',
    content       VARCHAR(1000)            DEFAULT NULL COMMENT '评价内容',
    images        VARCHAR(1000)            DEFAULT NULL COMMENT '晒图，逗号分隔',
    anonymous     TINYINT         NOT NULL DEFAULT 0 COMMENT '是否匿名 0否 1是',
    reply         VARCHAR(500)             DEFAULT NULL COMMENT '商家回复',
    reply_time    DATETIME                 DEFAULT NULL COMMENT '回复时间',
    status        TINYINT         NOT NULL DEFAULT 1 COMMENT '状态 0隐藏 1显示',
    edit_count    INT             NOT NULL DEFAULT 0 COMMENT '修改次数',
    last_edit_time DATETIME       DEFAULT NULL COMMENT '最近修改时间',
    follow_up     VARCHAR(1000)            DEFAULT NULL COMMENT '追评内容',
    follow_up_images VARCHAR(1000)         DEFAULT NULL COMMENT '追评晒图，逗号分隔',
    follow_up_time DATETIME                DEFAULT NULL COMMENT '追评时间',
    create_time   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted       TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除 0否 1是',
    PRIMARY KEY (id),
    UNIQUE KEY uk_order_id (order_id),
    KEY idx_activity_status (activity_id, status),
    KEY idx_venue_status (venue_id, status),
    KEY idx_user (user_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='评价表';

-- ---------------------------------------------------------------------
-- 本地消息表（最终一致性）
--   下单成功后写一条「扣库存已成功、需通知」的消息？实际用法相反：
--   1) order-service 本地事务内写 t_order + 写 t_local_message(status=0)
--   2) 定时任务扫描 status=0 且 next_retry<=now 的记录，调用下游（如 user-service 核销券）
--   3) 成功置 status=1，失败 retry_count+1 并指数退避，超过 3 次置 status=2 待人工
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS t_local_message;
CREATE TABLE t_local_message
(
    id           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    biz_type     VARCHAR(50)     NOT NULL COMMENT '业务类型 ORDER_PAID/ORDER_CANCELLED/ORDER_VERIFIED/ORDER_REFUNDED',
    biz_id       VARCHAR(64)     NOT NULL COMMENT '业务主键（订单号等）',
    payload      TEXT                     DEFAULT NULL COMMENT '消息体 JSON',
    status       TINYINT         NOT NULL DEFAULT 0 COMMENT '状态 0待投递 1成功 2失败待人工',
    retry_count  INT             NOT NULL DEFAULT 0 COMMENT '已重试次数',
    next_retry   DATETIME                 DEFAULT NULL COMMENT '下次重试时间',
    error_msg    VARCHAR(500)             DEFAULT NULL COMMENT '最后一次失败原因',
    create_time  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted      TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除 0否 1是',
    PRIMARY KEY (id),
    KEY idx_status_retry (status, next_retry),
    KEY idx_biz (biz_type, biz_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='本地消息表';

-- ---------------------------------------------------------------------
-- 拼场成团记录（可选功能，用于"最低成团人数"判定）
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS t_group_buy;
CREATE TABLE t_group_buy
(
    id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    session_id    BIGINT UNSIGNED NOT NULL COMMENT '场次 ID',
    activity_id   BIGINT UNSIGNED NOT NULL COMMENT '项目 ID',
    venue_id      BIGINT UNSIGNED NOT NULL COMMENT '门店 ID',
    min_group     INT             NOT NULL COMMENT '最低成团人数',
    current_people INT            NOT NULL DEFAULT 0 COMMENT '当前已支付人数',
    deadline      DATETIME        NOT NULL COMMENT '成团判定截止时间（开场前 X 小时）',
    status        TINYINT         NOT NULL DEFAULT 0 COMMENT '状态 0拼团中 1已成团 2已流团',
    judge_time    DATETIME                 DEFAULT NULL COMMENT '判定时间',
    create_time   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted       TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除 0否 1是',
    PRIMARY KEY (id),
    UNIQUE KEY uk_session_id (session_id),
    KEY idx_status_deadline (status, deadline)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT ='拼场成团表';
