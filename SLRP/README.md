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
| 前端 | Vite + Vue 3 + Element Plus（+ ECharts） |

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
    ├── leisure-web-user          用户端（Vue3 + Element Plus）            :5173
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

### 1. 场次级库存防超卖

库存扣减不经过「先查后改」，而是一条带条件的原子更新，把判断和写入交给数据库：
`deductStock` 影响行数为 0 就代表名额不足或场次已满，直接拒绝下单，不依赖任何应用层假设。
`remaining_seats` 与 `booked_seats` 成对更新，并由 `status` 字段表达「已约满」，避免用户选到满场。

同一场次即使在 400 并发下也只有 `total_seats` 个订单能成功，其余全部在 SQL 层被挡掉，**零超卖**。

### 2. 订单状态机与幂等

状态流转全部用条件更新（`WHERE id = ? AND status = 期望值`）实现，把「当前状态是否允许该操作」交给数据库判定。
支付回调做两层幂等：先按支付流水号标记成功，再按订单状态标记已支付，任一层命中即视为重复回调，不会重复发货。

### 3. 最终一致性

下单扣库存、支付成功、核销、退款等跨服务动作写入本地消息表，由定时任务扫描投递并支持指数退避重试。
投递结果以**业务码**判断，而不是只看 HTTP 200，避免下游返回失败但被误判为成功。

### 4. 阶梯退改

退改手续费由规则表配置（提前 N 小时 / 扣费比例），支持平台默认、门店级、项目级三级作用域，
命中优先级为 `项目级 > 门店级 > 平台默认`，手续费计算只在场馆服务一处实现，订单服务远程调用，避免逻辑复制。

### 5. 网关统一鉴权

网关校验 JWT 后把用户身份写入内部请求头透传，**先剥离外部传入的同名头再注入**，防止伪造身份；
业务服务侧再用注解做二次角色校验。内部接口（`/inner/**`）在网关层直接拒绝外部访问。

## 快速开始

### 1. 环境

JDK 17、Maven 3.9+、MySQL 8.0、Redis 5.0+、Node 18+。

### 2. 建库

```bash
mysql -uroot -p --default-character-set=utf8mb4 < SLRP/backend/sql/01-schema-user.sql
mysql -uroot -p --default-character-set=utf8mb4 < SLRP/backend/sql/02-schema-venue.sql
mysql -uroot -p --default-character-set=utf8mb4 < SLRP/backend/sql/03-schema-order.sql
mysql -uroot -p --default-character-set=utf8mb4 < SLRP/backend/sql/04-init-data.sql
```

### 3. 启动后端

启动顺序：**Eureka → 各业务服务 → 网关**，命令需在 `SLRP/backend` 目录下执行。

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

> `settings.xml` 的 `localRepository` 是相对路径 `../../.m2repo`，因此**必须在 `SLRP/backend` 目录下执行 `mvn -s settings.xml`**；
> 在子模块目录里执行会解析到别处并重新下载依赖。若你的机器能正常写全局仓库，也可以忽略它直接 `mvn`。

### 4. 启动前端

两个前端是独立工程，通过 `vite.config.js` 的 proxy 把 `/api` 转发到网关，前端代码里不出现后端主机地址。

```bash
cd SLRP/frontend/leisure-web-user && npm install && npm run dev    # :5173
cd SLRP/frontend/leisure-web-admin && npm install && npm run dev   # :5174
```

### 5. 一键启停（Windows）

```bash
SLRP/backend/start-all.bat      # 依次拉起 Redis/Eureka/三个服务/网关/两个前端
SLRP/backend/stop-all.bat       # 按端口关闭全部进程
SLRP/backend/build-all.bat      # 全量构建后端 + 两个前端
```

### 6. 演示账号

| 角色 | 手机号 | 密码 |
| --- | --- | --- |
| C 端用户 | 13800000001 | 123456 |
| 商家 | 13900000001 | 123456 |
| 管理员 | 13700000001 | 123456 |

短信验证码为模拟实现，固定 `123456`。

## 实现范围说明

- 支付是**模拟网关**，保留了完整的流水与回调骨架，替换真实渠道只需替换网关实现并补验签
- 图片存本地磁盘并做静态资源映射，未接入对象存储
- 距离由 Haversine 公式在应用层计算，未接入地图服务
- 通知能力由订单域本地消息表替代，未单独部署通知服务
- 拼场（组团成团）表结构与开关已就绪，默认关闭
