# SLRP · 线下休闲体验预约平台

> 基于 Spring Cloud 的线下休闲体验预约平台的设计与实现（毕业设计）

剧本杀 / 密室逃脱 / 桌游 / 手作陶艺 / 烘焙 / 射箭 —— 这类线下休闲体验的预约有一个共同特征：
**卖的不是商品，而是「某天某个时段的一批名额」**。因此本平台围绕「门店 → 体验项目 → 场次」三级结构建模，
核心闭环是「选时段 → 选人数 → 下单支付 → 到场核销 → 评价」。

## 技术栈

| 层次 | 选型 |
| --- | --- |
| 运行时 | JDK 17 |
| 微服务框架 | Spring Boot 3.3.4 + Spring Cloud 2023.0.3 |
| 注册中心 | Eureka |
| 服务网关 | Spring Cloud Gateway（WebFlux） |
| 服务调用 | OpenFeign + LoadBalancer |
| 持久层 | MyBatis-Plus 3.5.7 + Druid |
| 数据库 | MySQL 8.0（按服务分库） |
| 缓存 | Redis 5.0 + Caffeine 多级缓存 |
| 鉴权 | JWT（HS384） |
| 接口文档 | springdoc-openapi 2.6.0 |
| 前端 | Vite + Vue 3 + Element Plus |

## 模块结构

```
SLRP
├── backend                       后端工程（Maven 多模块）
│   ├── pom.xml                   父 POM
│   ├── settings.xml              工作区 Maven 配置（本地仓库 + 阿里云镜像）
│   ├── slrp-common               公共模块：统一返回、异常、JWT、上下文、MyBatis-Plus 配置
│   ├── slrp-api                  服务间契约：Feign 接口 + 跨服务 DTO（无实现，避免循环依赖）
│   ├── slrp-eureka               注册中心                                :8761
│   ├── slrp-gateway              网关：路由、JWT 校验、限流、跨域          :8080
│   ├── slrp-user                 用户服务：账号、会员、优惠券、收藏足迹     :8081
│   ├── slrp-venue                场馆服务：门店、项目、场次、排期、核销     :8082
│   ├── slrp-order                交易服务：下单、支付、超时、退款、评价     :8083
│   ├── sql/                      建库脚本与初始化数据
│   └── start-all.bat / stop-all.bat / build-all.bat
└── frontend                      前端工程
    ├── leisure-web-user          用户端（Vue3 + Element Plus）          :5173
    └── leisure-web-admin         商家与运营后台（Vue3 + Element Plus + ECharts）:5174
```

**为什么单独抽 `slrp-api`**：`venue` 要校验场次、`order` 要扣库存，两者互相需要对方的 DTO 与调用声明。
若把 Feign 接口放在各自的 service 模块里，Maven 会出现 `venue → order → venue` 的循环依赖。
把「契约」与「实现」分离后，依赖方向单向收敛为 `service → api → common`。

## 数据库

按服务边界拆三个库，**跨库只读一律通过 Feign 调对方服务，不直连对方库**：

| 库 | 表 |
| --- | --- |
| `leisure_user` | t_user、t_member、t_coupon、t_user_coupon、t_favorite、t_browse_history |
| `leisure_venue` | t_merchant、t_category、t_venue、t_activity、t_activity_image、t_session、t_session_template、t_refund_rule |
| `leisure_order` | t_order、t_order_item、t_payment、t_refund、t_verify_record、t_review、t_local_message、t_group_buy |

## 核心设计点

### 1. 场次级库存与防超卖

库存不在「项目」上，而在「场次」上：一个项目某天某时段只有 N 个名额。
扣减用**单条 SQL 的条件更新**，把「判断」和「扣减」压进同一个原子操作：

```sql
UPDATE t_session
   SET remaining_seats = remaining_seats - #{n}
 WHERE id = #{sessionId} AND remaining_seats >= #{n}
```

受影响行数为 0 即表示名额不足。对比常见的「先 select 剩余再 update」写法，
后者在两个事务同时读到 3 个名额时会各自认为够用，最终卖出 6 个——超卖。

### 2. 订单状态机

```
待支付(0) --支付--> 待使用(1) --核销--> 已完成(3) --评价--> 已评价(4)
   |                    |
   | 超时/取消           | 申请退款
   v                    v
已取消(2)            退款中(5) --同意--> 已退款(6)
                        |
                        +--驳回--> 待使用(1)
```

状态流转集中在 service 层用 `assertStatus(...)` 收口，避免在多个 Controller 里散落 if-else。

### 3. 下单-支付的最终一致性

下单需要同时做三件事：扣场次库存（venue 库）、锁优惠券（user 库）、写订单（order 库）。
分布式事务用 **本地消息表 + 定时补偿**：订单与消息记录在同一本地事务内落库，
后台任务扫描未完成消息并重试（最多 3 次，指数退避），实现最终一致。

### 4. 阶梯退改规则

退改手续费不硬编码，而是配置在 `t_refund_rule`：

| 提前时长 | 手续费率 |
| --- | --- |
| ≥ 24h | 0% |
| 2h ~ 24h | 30% |
| < 2h | 100%（不可退） |

规则以「区间」形式存储（`min_hours_before` / `max_hours_before` / `fee_rate`），
改规则只改数据不改代码，退款时把命中的规则快照进 `t_refund.rule_snapshot` 便于对账。

### 5. 网关统一鉴权

网关解析 JWT 后把 `X-User-Id / X-User-Role / X-User-Name` 写入请求头透传给下游，
业务服务只信任这些头，不需要重复验签。为防止绕过网关直连服务端口越权，
业务服务侧还有 `@RequireRole` 注解做二次校验（`RoleInterceptor`）。

## 快速开始

### 1. 环境要求

- JDK 17
- Maven 3.9+
- MySQL 8.0
- Redis 5.0+
- Node.js 18+

### 2. 初始化数据库

```bash
mysql -uroot -p --default-character-set=utf8mb4 < SLRP/backend/sql/01-schema-user.sql
mysql -uroot -p --default-character-set=utf8mb4 < SLRP/backend/sql/02-schema-venue.sql
mysql -uroot -p --default-character-set=utf8mb4 < SLRP/backend/sql/03-schema-order.sql
mysql -uroot -p --default-character-set=utf8mb4 < SLRP/backend/sql/04-init-data.sql
```

### 3. 启动后端

启动顺序：**Eureka → 各业务服务 → 网关**。后端 commands 需要在 `SLRP/backend` 目录下执行。

```bash
cd SLRP/backend
mvn -s settings.xml clean package -DskipTests

java -jar slrp-eureka/target/slrp-eureka.jar
java -jar slrp-user/target/slrp-user.jar
java -jar slrp-venue/target/slrp-venue.jar
java -jar slrp-order/target/slrp-order.jar
java -jar slrp-gateway/target/slrp-gateway.jar
```

统一入口 `http://localhost:8080`，注册中心控制台 `http://localhost:8761`。

### 4. 启动前端

两个前端都是独立的 Vite 工程，通过 `vite.config.js` 里的 proxy 把 `/api` 转发到网关 `http://localhost:8080`，
因此前端代码里不出现任何后端主机地址。**两个工程需要分别安装依赖。**

```bash
# 用户端（C 端）
cd SLRP/frontend/leisure-web-user
npm install
npm run dev          # http://localhost:5173

# 商家与运营后台（B 端 + A 端）
cd SLRP/frontend/leisure-web-admin
npm install
npm run dev          # http://localhost:5174
```

生产构建：`npm run build`（产物在各自的 `dist/` 目录，可交由 nginx 托管）。

**两个前端的分工**：

| 工程 | 入口 | 面向 | 页面 |
| --- | --- | --- | --- |
| `leisure-web-user` | :5173 | C 端用户 | 首页、项目列表、项目详情（场次日历）、门店、下单、订单、核销码、个人中心（券包/收藏/足迹） |
| `leisure-web-admin` | :5174 | B 端商家 + A 端管理员 | 商家：看板、门店、项目、排期、订单、退款、核销台<br>管理员：平台总览、商家审核、门店/项目巡检、全平台订单、退款仲裁、评价审核、用户管理、退改规则、品类字典 |

后台是**一套 Layout 按角色渲染菜单**：商家登录只看到 7 个经营菜单，管理员只看到 10 个运营菜单，
路由守卫里的 `meta.role` 与后端 `@RequireRole` 双重限制——前端藏菜单只是体验优化，真正拦截在服务端。

### 5. 一键启停（Windows）

脚本都放在 `SLRP/backend/` 下（内部已按相对路径定位 `SLRP/frontend` 与工作区 `.tools`）：

```bash
SLRP/backend/start-all.bat    # 依次启动 Redis → Eureka → 三个业务服务 → 网关 → 两个前端（等待端口就绪）
SLRP/backend/stop-all.bat     # 按端口号关闭全部进程
SLRP/backend/build-all.bat    # 后端 mvn clean package + 两个前端 npm install & build
```

### 6. 接口文档

各服务启动后访问 `http://localhost:8081/swagger-ui.html`（端口按服务替换），
或经网关 `http://localhost:8080/doc.html`。

详细的接口清单见 [`docs/04-接口文档.md`](docs/04-接口文档.md)。

### 7. 演示账号

| 角色 | 账号 | 密码 |
| --- | --- | --- |
| 普通用户 | 13800000001 | 123456 |
| 商家 | 13900000001 | 123456 |
| 管理员 | 13700000001 | 123456 |

验证码在演示环境固定为 `123456`（不接真实短信网关）。

## 界面预览

### 用户端（:5173）

| 首页 | 体验项目 |
| --- | --- |
| ![首页](docs/images/user-home.png) | ![体验项目](docs/images/user-activities.png) |

| 项目详情 · 场次日历 | 确认预约 |
| --- | --- |
| ![项目详情](docs/images/user-activity-detail.png) | ![确认预约](docs/images/user-booking.png) |

| 我的订单 | 订单详情 · 核销码 |
| --- | --- |
| ![我的订单](docs/images/user-orders.png) | ![订单详情](docs/images/user-order-detail.png) |

### 商家与运营后台（:5174）

| 商家经营看板 | 场次排期 |
| --- | --- |
| ![商家看板](docs/images/admin-merchant-dashboard.png) | ![场次排期](docs/images/admin-merchant-sessions.png) |

| 到店核销台 | 平台总览 |
| --- | --- |
| ![核销台](docs/images/admin-merchant-verify.png) | ![平台总览](docs/images/admin-dashboard.png) |

| 退改规则配置 | 评价审核 |
| --- | --- |
| ![退改规则](docs/images/admin-refund-rules.png) | ![评价审核](docs/images/admin-reviews.png) |

> 其余页面截图见 [`docs/images/`](docs/images/)，共 25 张（用户端 10 张 + 后台 15 张）。

## 文档索引

| 文档 | 内容 |
| --- | --- |
| [`docs/00-环境检测报告.md`](docs/00-环境检测报告.md) | 本机 JDK / Maven / MySQL / Redis / Node 环境实测结果与踩坑记录 |
| [`docs/01-总体开发计划.md`](docs/01-总体开发计划.md) | 业务建模、功能清单、模块划分、里程碑与工期 |
| [`docs/02-系统设计说明.md`](docs/02-系统设计说明.md) | 需求分析、技术选型、分库设计、核心流程与关键决策依据 |
| [`docs/03-数据库设计说明.md`](docs/03-数据库设计说明.md) | 三库 22 张表逐表字段、索引设计、跨库一致性约束 |
| [`docs/04-接口文档.md`](docs/04-接口文档.md) | 约 110 个接口的路径、角色、请求响应示例与完整下单流程 |
| [`docs/05-测试报告.md`](docs/05-测试报告.md) | 102 项冒烟断言、防超卖压测对照实验、状态机与权限用例、缺陷记录 |

## 目录说明

```
docs/                            设计文档、环境报告、开发计划、测试报告、界面截图
SLRP/
├── backend/                     后端工程（Maven 多模块，父 POM 在此）
│   ├── slrp-common/             公共模块
│   ├── slrp-api/                服务间契约
│   ├── slrp-*/                  各微服务
│   ├── sql/                     建库脚本与初始化数据
│   ├── settings.xml             工作区 Maven 配置
│   └── start-all.bat / stop-all.bat / build-all.bat
└── frontend/
    ├── leisure-web-user/        用户端前端工程
    └── leisure-web-admin/       商家与运营后台前端工程
```

## 说明

- 支付为**模拟网关**，保留 `PaymentGateway` 接口便于替换真实渠道
- 图片存本地磁盘并做静态资源映射，未接入 OSS
- 距离计算用 Haversine 公式，未接入地图服务
- `settings.xml` 是本工作区的 Maven 配置：`localRepository` 用相对路径 `../../.m2repo`
  指向工作区根下的 `.m2repo`（打包后无需改盘符），镜像用阿里云。
  **必须在 `SLRP/backend` 目录下执行 `mvn -s settings.xml`**，在子模块目录执行会解析到别处并重新下载依赖。
  若你的机器能正常写全局仓库，也可忽略它直接 `mvn` 构建
