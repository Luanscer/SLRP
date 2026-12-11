-- =====================================================================
--  线下休闲体验预约平台 - 初始化演示数据
--  执行顺序：01-schema-user.sql → 02-schema-venue.sql → 03-schema-order.sql
--            → 04-init-data.sql
--  说明：
--    1. 密码统一为 123456 的 BCrypt 散列（强度 10）
--    2. 场次日期用 CURDATE() 相对生成，保证任何时间执行都有可预约场次
--    3. 品类为混合六大类：剧本杀 / 密室逃脱 / 桌游 / 手作陶艺 / 烘焙 / 射箭
-- =====================================================================

-- =====================================================================
-- 一、用户库：账号、会员、优惠券
-- =====================================================================
USE leisure_user;

-- 三个演示账号（密码 123456）
--   13800000001 普通用户
--   13900000001 商家账号（绑定商家 1）
--   13700000001 平台管理员
INSERT INTO t_user (id, phone, password, username, avatar, gender, role, merchant_id, status)
VALUES (1001, '13800000001', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTVKIUi',
        '小鹿同学', NULL, 2, 'USER', NULL, 1),
       (1002, '13900000001', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTVKIUi',
        '迷城店主', NULL, 1, 'MERCHANT', 1, 1),
       (1003, '13700000001', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTVKIUi',
        '平台运营', NULL, 0, 'ADMIN', NULL, 1)
ON DUPLICATE KEY UPDATE username = VALUES(username);

-- 会员信息（普通用户预置一些成长值，便于演示等级折扣）
INSERT INTO t_member (user_id, level, growth, total_consume, order_count, discount)
VALUES (1001, 1, 680, 680.00, 4, 0.98),
       (1002, 0, 0, 0.00, 0, 1.00),
       (1003, 0, 0, 0.00, 0, 1.00)
ON DUPLICATE KEY UPDATE growth = VALUES(growth);

-- 优惠券模板
INSERT INTO t_coupon (id, title, type, threshold, value, total_count, remain_count,
                      limit_per_user, limit_venue_id, start_time, end_time, status, remark)
VALUES (1, '新人无门槛 8.5 折', 2, 0.00, 0.85, 0, 0, 1, NULL,
        DATE_SUB(NOW(), INTERVAL 30 DAY), DATE_ADD(NOW(), INTERVAL 180 DAY), 1, '新用户专享，全平台通用'),
       (2, '满 200 减 30', 1, 200.00, 30.00, 1000, 1000, 2, NULL,
        DATE_SUB(NOW(), INTERVAL 10 DAY), DATE_ADD(NOW(), INTERVAL 90 DAY), 1, '全平台通用'),
       (3, '满 100 减 15', 1, 100.00, 15.00, 500, 500, 1, NULL,
        DATE_SUB(NOW(), INTERVAL 10 DAY), DATE_ADD(NOW(), INTERVAL 60 DAY), 1, '周末专享'),
       (4, '迷城剧本杀专享满 300 减 60', 1, 300.00, 60.00, 200, 200, 1, 1,
        DATE_SUB(NOW(), INTERVAL 5 DAY), DATE_ADD(NOW(), INTERVAL 60 DAY), 1, '仅限迷城探案馆使用')
ON DUPLICATE KEY UPDATE title = VALUES(title);


-- =====================================================================
-- 二、场馆库：商家、品类、门店、项目、场次、退改规则
-- =====================================================================
USE leisure_venue;

-- ---------------------------------------------------------------------
-- 商家
-- ---------------------------------------------------------------------
INSERT INTO t_merchant (id, merchant_name, license_no, contact_name, contact_phone, email,
                        logo, description, audit_status, audit_remark, audit_time, status)
VALUES (1, '迷城文化娱乐有限公司', '91310000MA1FL8XX01', '王迷城', '13900000001',
        'micheng@example.com', '/images/merchant/micheng.png',
        '专注沉浸式剧本杀与密室逃脱 8 年，上海 3 家直营门店。', 1, '资质齐全，通过', NOW(), 1),
       (2, '陶心手作工作室', '91310000MA1FL8XX02', '李陶', '13900000002',
        'taoxin@example.com', '/images/merchant/taoxin.png',
        '陶艺、烘焙、手作一站式体验空间，适合亲子与团建。', 1, '通过', NOW(), 1),
       (3, '箭道体育发展有限公司', '91310000MA1FL8XX03', '赵箭', '13900000003',
        'jiandao@example.com', '/images/merchant/jiandao.png',
        '专业射箭场馆，国家级教练执教。', 0, NULL, NULL, 1)
ON DUPLICATE KEY UPDATE merchant_name = VALUES(merchant_name);

-- ---------------------------------------------------------------------
-- 品类（六大类）
-- ---------------------------------------------------------------------
INSERT INTO t_category (id, name, icon, parent_id, sort, status)
VALUES (1, '剧本杀', '/icons/jubensha.png', 0, 1, 1),
       (2, '密室逃脱', '/icons/mishi.png', 0, 2, 1),
       (3, '桌游', '/icons/zhuoyou.png', 0, 3, 1),
       (4, '手作陶艺', '/icons/taoyi.png', 0, 4, 1),
       (5, '烘焙', '/icons/hongbei.png', 0, 5, 1),
       (6, '射箭', '/icons/shejian.png', 0, 6, 1)
ON DUPLICATE KEY UPDATE name = VALUES(name);

-- ---------------------------------------------------------------------
-- 门店
-- ---------------------------------------------------------------------
INSERT INTO t_venue (id, merchant_id, venue_name, address, city, district, latitude, longitude,
                     phone, cover_image, images, description, business_hours, facilities,
                     rating, review_count, order_count, status)
VALUES (1, 1, '迷城探案馆·静安店', '上海市静安区南京西路 1266 号恒隆广场 5 层', '上海', '静安区',
        31.2304000, 121.4737000, '021-62881234', '/images/venue/micheng-jingan.jpg',
        '/images/venue/micheng-jingan-1.jpg,/images/venue/micheng-jingan-2.jpg',
        '8 个主题包厢，全部为实景装修，配备专业 DM。恐怖主题可选难度。',
        '10:00-24:00', '免费停车,WiFi,储物柜,休息区', 4.80, 326, 1580, 1),
       (2, 1, '迷城密室·徐汇店', '上海市徐汇区漕溪北路 88 号圣爱大厦 3 层', '上海', '徐汇区',
        31.1885000, 121.4370000, '021-64321100', '/images/venue/micheng-xuhui.jpg',
        '/images/venue/micheng-xuhui-1.jpg,/images/venue/micheng-xuhui-2.jpg',
        '5 个机械+真人 NPC 混合密室，主打科幻与悬疑。',
        '10:00-23:00', 'WiFi,储物柜,饮品吧', 4.65, 210, 940, 1),
       (3, 2, '陶心手作·田子坊店', '上海市黄浦区泰康路 210 弄田子坊 12 号', '上海', '黄浦区',
        31.2088000, 121.4690000, '021-64662233', '/images/venue/taoxin-tzf.jpg',
        '/images/venue/taoxin-tzf-1.jpg,/images/venue/taoxin-tzf-2.jpg',
        '拉坯、捏塑、彩绘全流程体验，作品可烧制后邮寄。',
        '09:30-21:00', 'WiFi,茶水,作品烧制', 4.90, 158, 620, 1),
       (4, 2, '陶心烘焙·静安店', '上海市静安区愚园路 68 号 2 层', '上海', '静安区',
        31.2240000, 121.4500000, '021-62550066', '/images/venue/taoxin-bake.jpg',
        '/images/venue/taoxin-bake-1.jpg',
        '法式甜点与面包烘焙体验，2 小时从原料到成品。',
        '10:00-21:00', 'WiFi,围裙,打包盒', 4.75, 96, 380, 1),
       (5, 3, '箭道射箭馆·浦东店', '上海市浦东新区世纪大道 8 号国金中心 B1', '上海', '浦东新区',
        31.2397000, 121.5012000, '021-58881234', '/images/venue/jiandao-pd.jpg',
        '/images/venue/jiandao-pd-1.jpg',
        '10 条 18 米箭道，反曲弓与复合弓均有，教练一对一带。',
        '10:00-22:00', 'WiFi,更衣室,器材租赁', 4.60, 74, 260, 0)
ON DUPLICATE KEY UPDATE venue_name = VALUES(venue_name);

-- ---------------------------------------------------------------------
-- 体验项目
-- ---------------------------------------------------------------------
INSERT INTO t_activity (id, venue_id, category_id, title, subtitle, cover_image, images,
                        description, highlights, duration_minutes, min_people, max_people,
                        price, original_price, min_group_size, refund_rule_id, advance_hours,
                        rating, review_count, sold_count, status)
VALUES (1, 1, 1, '《长安十二时辰》沉浸剧本杀', '7 人本 · 唐风实景 · 专业 DM 带本',
        '/images/activity/changan.jpg',
        '/images/activity/changan-1.jpg,/images/activity/changan-2.jpg',
        '改编自同名小说，玩家扮演长安城中的各色人物，在 4 小时内破解谜案。全套唐风服化道，实景搭建。',
        '实景唐风,专业DM,含茶点,可换装', 240, 7, 7, 268.00, 328.00, 6, 1, 2, 4.90, 128, 640, 1),
       (2, 1, 1, '《雾隐山庄》6 人恐怖密室剧本', '进阶恐怖 · 需一定心理承受力',
        '/images/activity/wuyin.jpg',
        '/images/activity/wuyin-1.jpg',
        '民国背景的恐怖悬疑本，含 1 名真人 NPC 追逐环节。胆小者慎入。',
        '真人NPC,微恐,民国风,含茶点', 210, 6, 6, 228.00, 268.00, 6, 1, 2, 4.70, 86, 410, 1),
       (3, 2, 2, '《星际回声》科幻密室逃脱', '机械解谜 · 4-6 人组队',
        '/images/activity/xingji.jpg',
        '/images/activity/xingji-1.jpg',
        '太空站场景，12 个连环机关，考验团队协作与逻辑推理。',
        '机械机关,科幻场景,无恐怖', 90, 2, 6, 158.00, 188.00, 0, 2, 1, 4.80, 152, 720, 1),
       (4, 2, 2, '《古墓迷踪》真人 NPC 密室', '真人 NPC 互动 · 5-8 人',
        '/images/activity/gumu.jpg',
        '/images/activity/gumu-1.jpg',
        '3 名真人 NPC 全程互动，含轻度追逐与声光电特效。',
        '真人NPC,声光电,团队协作', 120, 4, 8, 198.00, 238.00, 5, 2, 1, 4.55, 98, 460, 1),
       (5, 3, 4, '陶艺拉坯体验课', '手把手教学 · 成品可烧制邮寄',
        '/images/activity/taoyi.jpg',
        '/images/activity/taoyi-1.jpg',
        '从揉泥、拉坯到修坯，2 小时做出属于自己的杯子或碗。烧制后 15 天可邮寄到家。',
        '零基础可玩,成品可带走,含烧制', 120, 1, 8, 168.00, 198.00, 0, 3, 2, 4.95, 210, 880, 1),
       (6, 3, 4, '亲子陶艺捏塑课', '适合 5 岁以上 · 家长陪同',
        '/images/activity/qinzi-taoyi.jpg',
        '/images/activity/qinzi-taoyi-1.jpg',
        '用捏塑法制作小动物摆件，锻炼动手能力，适合亲子周末。',
        '亲子友好,零基础,含材料', 90, 2, 10, 128.00, 158.00, 0, 3, 1, 4.85, 76, 320, 1),
       (7, 4, 5, '法式可颂烘焙课', '2 小时从面团到出炉',
        '/images/activity/kesong.jpg',
        '/images/activity/kesong-1.jpg',
        '学习开酥、整形、发酵全过程，成品 6 只可带走。',
        '零基础,成品带走,含配方', 120, 2, 8, 228.00, 268.00, 4, 3, 2, 4.75, 64, 240, 1),
       (8, 4, 5, '生日蛋糕 DIY', '6 寸蛋糕 · 可定制装饰',
        '/images/activity/dangao.jpg',
        '/images/activity/dangao-1.jpg',
        '从戚风胚到抹面裱花，做出一个完整的 6 寸生日蛋糕。',
        '成品带走,可定制,含食材', 150, 1, 6, 268.00, 318.00, 0, 3, 2, 4.80, 52, 180, 1),
       (9, 5, 6, '射箭入门体验（10 米道）', '教练一对一带 · 含器材',
        '/images/activity/shejian-ru.jpg',
        '/images/activity/shejian-ru-1.jpg',
        '国家级教练讲解站姿、搭箭、撒放，40 支箭打靶练习。',
        '教练带练,含器材,零基础', 60, 1, 10, 98.00, 128.00, 0, 4, 1, 4.60, 42, 160, 1),
       (10, 5, 6, '射箭进阶训练（18 米道）', '适合有基础学员',
        '/images/activity/shejian-jin.jpg',
        '/images/activity/shejian-jin-1.jpg',
        '18 米标准道，含动作纠正与体能训练，60 支箭。',
        '专业箭道,动作纠正,含器材', 90, 1, 8, 158.00, 198.00, 0, 4, 2, 4.50, 28, 95, 1),
       (11, 1, 3, '周末桌游局（狼人杀/阿瓦隆）', '含饮品 · 主持人带玩',
        '/images/activity/zhuoyou.jpg', NULL,
        '每周六日下午固定开桌，主持人带玩，新手友好。',
        '主持人带玩,含饮品,新手友好', 180, 4, 12, 68.00, 88.00, 0, 1, 0, 4.65, 38, 210, 1),
       (12, 1, 1, '《民国往事》情感本', '情感演绎 · 6 人本',
        '/images/activity/minguo.jpg', NULL,
        '情感沉浸本，含 NPC 演绎环节，建议带纸巾。',
        '情感演绎,含NPC,含茶点', 240, 6, 6, 288.00, 348.00, 6, 1, 2, 4.88, 74, 320, 0)
ON DUPLICATE KEY UPDATE title = VALUES(title);

-- 项目图集（详情页逐张管理用）
DELETE FROM t_activity_image WHERE activity_id BETWEEN 1 AND 12;
INSERT INTO t_activity_image (activity_id, url, sort)
VALUES (1, '/images/activity/changan-1.jpg', 0),
       (1, '/images/activity/changan-2.jpg', 1),
       (1, '/images/activity/changan-3.jpg', 2),
       (5, '/images/activity/taoyi-1.jpg', 0),
       (5, '/images/activity/taoyi-2.jpg', 1);

-- ---------------------------------------------------------------------
-- 退改规则
--   作用域：activityId 非空=项目级；venueId 非空=门店级；都空=平台默认
--   优先级：项目级 > 门店级 > 平台默认
-- ---------------------------------------------------------------------
DELETE FROM t_refund_rule;
INSERT INTO t_refund_rule (id, rule_name, venue_id, activity_id,
                           min_hours_before, max_hours_before, fee_rate, status)
VALUES -- 平台默认：24h 以上免费，2~24h 扣 30%，2h 内不可退
       (1, '平台默认-免费退', NULL, NULL, 24, 100000, 0.00, 1),
       (2, '平台默认-收 30%', NULL, NULL, 2, 24, 0.30, 1),
       (3, '平台默认-不可退', NULL, NULL, 0, 2, 1.00, 1),
       -- 迷城门店级：更严格（48h 以上才免费）
       (4, '迷城-免费退', 1, NULL, 48, 100000, 0.00, 1),
       (5, '迷城-收 50%', 1, NULL, 6, 48, 0.50, 1),
       (6, '迷城-不可退', 1, NULL, 0, 6, 1.00, 1),
       -- 项目级：陶艺拉坯成本高，72h 以上才免费
       (7, '陶艺-免费退', NULL, 5, 72, 100000, 0.00, 1),
       (8, '陶艺-收 40%', NULL, 5, 24, 72, 0.40, 1),
       (9, '陶艺-不可退', NULL, 5, 0, 24, 1.00, 1)
ON DUPLICATE KEY UPDATE rule_name = VALUES(rule_name);

-- ---------------------------------------------------------------------
-- 场次（库存载体）
--   用 CURDATE() 相对生成，保证执行后未来 7 天都有可预约场次
--   注意：唯一索引 uk_activity_date_start(activity_id, session_date, start_time)
-- ---------------------------------------------------------------------
DELETE FROM t_session;

-- 辅助：为项目 1/2/3/4 生成未来 7 天、每天 3 个时段的场次
INSERT INTO t_session (activity_id, venue_id, session_date, start_time, end_time,
                       total_seats, remaining_seats, price, min_group_size,
                       booked_seats, verified_seats, status, remark)
SELECT a.id,
       a.venue_id,
       DATE_ADD(CURDATE(), INTERVAL d.n DAY),
       t.start_time,
       t.end_time,
       t.seats,
       t.seats,
       a.price,
       a.min_group_size,
       0,
       0,
       1,
       '系统初始化'
FROM t_activity a
         JOIN (SELECT 0 AS n UNION SELECT 1 UNION SELECT 2 UNION SELECT 3
               UNION SELECT 4 UNION SELECT 5 UNION SELECT 6) d
         JOIN (SELECT CAST('13:30:00' AS TIME) AS start_time, CAST('17:30:00' AS TIME) AS end_time, 8 AS seats
               UNION ALL
               SELECT CAST('18:00:00' AS TIME), CAST('22:00:00' AS TIME), 8
               UNION ALL
               SELECT CAST('19:00:00' AS TIME), CAST('21:30:00' AS TIME), 6) t
WHERE a.id IN (1, 2, 11, 12);

-- 密室（90 分钟一场，每天 5 场）
INSERT INTO t_session (activity_id, venue_id, session_date, start_time, end_time,
                       total_seats, remaining_seats, price, min_group_size,
                       booked_seats, verified_seats, status, remark)
SELECT a.id,
       a.venue_id,
       DATE_ADD(CURDATE(), INTERVAL d.n DAY),
       t.start_time,
       ADDTIME(t.start_time, '01:30:00'),
       6,
       6,
       a.price,
       a.min_group_size,
       0,
       0,
       1,
       '系统初始化'
FROM t_activity a
         JOIN (SELECT 0 AS n UNION SELECT 1 UNION SELECT 2 UNION SELECT 3
               UNION SELECT 4 UNION SELECT 5 UNION SELECT 6) d
         JOIN (SELECT CAST('10:00:00' AS TIME) AS start_time
               UNION ALL SELECT CAST('13:00:00' AS TIME)
               UNION ALL SELECT CAST('15:00:00' AS TIME)
               UNION ALL SELECT CAST('17:00:00' AS TIME)
               UNION ALL SELECT CAST('19:30:00' AS TIME)) t
WHERE a.id IN (3, 4);

-- 手作/烘焙/射箭（时段较长，每天 4 场）
INSERT INTO t_session (activity_id, venue_id, session_date, start_time, end_time,
                       total_seats, remaining_seats, price, min_group_size,
                       booked_seats, verified_seats, status, remark)
SELECT a.id,
       a.venue_id,
       DATE_ADD(CURDATE(), INTERVAL d.n DAY),
       t.start_time,
       ADDTIME(t.start_time, SEC_TO_TIME(a.duration_minutes * 60)),
       8,
       8,
       a.price,
       a.min_group_size,
       0,
       0,
       1,
       '系统初始化'
FROM t_activity a
         JOIN (SELECT 0 AS n UNION SELECT 1 UNION SELECT 2 UNION SELECT 3) d
         JOIN (SELECT CAST('10:00:00' AS TIME) AS start_time
               UNION ALL SELECT CAST('13:00:00' AS TIME)
               UNION ALL SELECT CAST('15:30:00' AS TIME)
               UNION ALL SELECT CAST('18:30:00' AS TIME)) t
WHERE a.id IN (5, 6, 7, 8, 9, 10)
  AND a.status = 1;

-- 制造一些「余量紧张」的场次，便于演示前端「仅剩 N 位」标签
UPDATE t_session
SET remaining_seats = 2,
    booked_seats     = total_seats - 2
WHERE activity_id = 1
  AND session_date = CURDATE()
  AND start_time = '19:00:00';

UPDATE t_session
SET remaining_seats = 0,
    booked_seats     = total_seats,
    status           = 2
WHERE activity_id = 3
  AND session_date = CURDATE()
  AND start_time = '10:00:00';

-- ---------------------------------------------------------------------
-- 周模板（演示「一键批量生成场次」）
-- ---------------------------------------------------------------------
DELETE FROM t_session_template;
INSERT INTO t_session_template (activity_id, venue_id, day_of_week, start_time, end_time,
                                total_seats, price, min_group_size, status)
VALUES (5, 3, 6, '10:00:00', '12:00:00', 8, 168.00, 0, 1),
       (5, 3, 7, '10:00:00', '12:00:00', 8, 168.00, 0, 1),
       (5, 3, 6, '14:00:00', '16:00:00', 8, 168.00, 0, 1),
       (7, 4, 6, '10:00:00', '12:00:00', 8, 228.00, 4, 1),
       (9, 5, 5, '19:00:00', '20:00:00', 10, 98.00, 0, 1);

-- 校验
SELECT '用户数' AS item, COUNT(*) AS cnt FROM leisure_user.t_user
UNION ALL SELECT '商家数', COUNT(*) FROM t_merchant
UNION ALL SELECT '品类数', COUNT(*) FROM t_category
UNION ALL SELECT '门店数', COUNT(*) FROM t_venue
UNION ALL SELECT '项目数', COUNT(*) FROM t_activity
UNION ALL SELECT '场次数', COUNT(*) FROM t_session
UNION ALL SELECT '退改规则数', COUNT(*) FROM t_refund_rule
UNION ALL SELECT '周模板数', COUNT(*) FROM t_session_template;
