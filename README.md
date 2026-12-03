# AI-MOP 智能营销运营平台

以运营商营销场景为蓝本的个人技术实践项目，使用 Java / Spring Boot 从数据库表、接口、缓存到消息消费完整实现活动管理、优惠券秒杀与消息触达，并通过故障注入和并发验证可靠性方案。

> 当前为非生产、个人学习项目。AI 层已完成消息、请求、响应模型抽象，尚未接入真实大模型 Provider，不包含已落地的 RAG 或 Agent 编排。

## 技术栈

| 层次 | 技术 |
| --- | --- |
| 开发语言与框架 | Java 17、Spring Boot 3.3.5、Spring Security、Spring AOP |
| 持久层 | MyBatis-Plus 3.5.7、MySQL 8 |
| 缓存与锁 | Redis 7、Lettuce、Redisson 3.35.0 |
| 消息 | RocketMQ 5.3.1、rocketmq-spring-boot-starter 2.3.1 |
| 认证与文档 | JWT（JJWT 0.12.6）、Knife4j / OpenAPI 3 |
| 文件处理 | Apache POI 5.2.3 |
| 构建 | Maven、Docker Compose |

## 已实现模块

### 1. 活动管理

- 活动创建、分页查询、审核与 Excel 导出。
- 状态机约束活动流转，覆盖 `SUBMITTED`、`RE_EDIT`、`APPROVED`、`ONLINE`、`REJECTED`、`OFFLINE`。
- Redis 缓存活动详情，处理缓存穿透、击穿与雪崩。
- 记录操作日志，并通过 traceId 关联请求处理链路。

### 2. 优惠券秒杀

- Redis Lua 原子扣减库存，避免先查后改的并发竞态。
- Set 实现一人一单，数据库唯一索引作为最终兜底。
- RocketMQ 发送领券通知，消费端使用唯一索引抢占和状态 CAS 保证幂等。
- 提供 100 并发抢 10 张券的验证脚本。

### 3. 消息触达

- 本地消息表：业务记录先落库，再发送消息，失败由定时任务补偿。
- 可靠投递：指数退避重试、30 秒扫描补偿、死信队列兜底。
- 消费幂等：数据库唯一索引、`DuplicateKeyException` 拦截、状态 CAS。
- 支持任意秒级延迟消息，以及基于 hashKey 的顺序消息。
- 顺序消息通过 `seq` 区分同一活动下的多条触达记录。
- traceId 随消息体透传，消费线程在 `finally` 中清理 MDC。
- 使用独立调度线程池执行到期扫描，避免默认单线程调度器阻塞。

### 4. AI 调用层（进行中）

当前已完成：

- `LlmMessage`：区分 system、user、assistant 消息。
- `LlmRequest`：封装 model、messages、temperature，并校验必填参数。
- `LlmResult`：承载模型、输出内容、Token 用量与降级标记。

后续方向为 Provider 抽象、Mock 实现和真实 API 接入；这些尚未完成的能力不计入当前实现。

## 项目结构

```text
src/main/java/com/aimop/
├── ai/                     # AI 消息与调用模型
├── common/                 # 统一响应、异常、traceId、限流等基础设施
├── config/                 # Redis、Web、调度等配置
├── controller/             # HTTP 接口
├── entity/                 # 数据实体
├── mapper/                 # MyBatis-Plus Mapper
├── mq/                     # 消息体、生产者、消费者与定时补偿
├── security/               # JWT 认证授权
├── service/                # 业务服务
└── statemachine/           # 活动状态机
src/main/resources/
├── application.yml         # 应用配置，凭据从环境变量读取
└── db/schema.sql           # 数据库初始化脚本
verify-*.sh                 # MQ 补偿、死信、幂等验证脚本
docker-compose.yml          # MySQL / Redis / RocketMQ 本地环境
docs/                       # 分阶段复盘与实现手册
```

## 本地启动

### 1. 环境要求

- JDK 17
- Maven 3.8+
- Docker Desktop（推荐用容器启动 MySQL、Redis、RocketMQ）
- Git Bash（运行 `.sh` 脚本时需要）

### 2. 配置环境变量

```bash
cp .env.example .env
```

编辑 `.env`，至少设置以下非占位值：

```dotenv
MYSQL_PASSWORD=你的数据库密码
MYSQL_ROOT_PASSWORD=你的数据库root密码
JWT_SECRET=至少32字节的随机密钥
```

Windows PowerShell 可用以下命令生成 JWT 密钥：

```powershell
$bytes = New-Object byte[] 32
[System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
[System.BitConverter]::ToString($bytes).Replace('-', '').ToLower()
```

Docker Compose 会自动读取项目根目录的 `.env`。直接在 IDEA 或 Git Bash 启动 Java 进程时，需要额外设置 `MYSQL_PASSWORD` 和 `JWT_SECRET`，因为应用不会自动读取 `.env` 文件。

### 3. 启动基础服务

```bash
docker compose up -d
docker compose ps
```

MySQL 首次启动时会自动执行 `src/main/resources/db/schema.sql`。RocketMQ 的 NameServer 为 `127.0.0.1:9876`，Broker 监听 `10911` 端口。

### 4. 启动应用

IDEA 中选择 `AIMopApplication` 启动，并在运行配置中设置：

```text
MYSQL_PASSWORD=你的数据库密码
JWT_SECRET=你的随机密钥
```

也可以使用 Git Bash：

```bash
export MYSQL_PASSWORD='你的数据库密码'
export JWT_SECRET='你的随机密钥'
./start-app.sh
```

`start-app.sh` 使用 JDK 17 编译并直接启动运行时 classpath，避免本地测试依赖不完整导致 `mvn spring-boot:run` 失败。脚本支持以下环境变量覆盖：

| 变量 | 用途 |
| --- | --- |
| `JAVA_HOME` | JDK 17 路径 |
| `MVN` | Maven 可执行文件或脚本路径 |
| `MAVEN_ARGS` | 额外 Maven 参数，默认 `-o` 离线构建 |
| `MAIN_CLASS` | 启动类，默认 `com.aimop.AIMopApplication` |

脚本会自动读取根目录 `.env` 中已导出的变量值，但不会打印文件内容。

### 5. 访问入口

- 应用：<http://localhost:8080>
- OpenAPI 文档：<http://localhost:8080/doc.html>
- 登录：`POST /api/auth/login`
- 活动列表：`GET /api/activities`

除登录、退出和刷新 Token 外，业务接口需要携带 Bearer Token。

## 验证脚本

脚本依赖 MySQL、RocketMQ、正在运行的应用及有效的登录 Token。执行前请设置 `.env.example` 中列出的 `MYSQL_BIN`、`JAVA_HOME`、`ROCKETMQ_HOME` 等变量。

| 脚本 | 验证内容 |
| --- | --- |
| `verify-compensate.sh` | 停止 Broker 后执行业务，再恢复 Broker，观察本地消息表补偿重发 |
| `verify-dlq.sh` | 注入 `FAIL_` 前缀券码，使消费持续失败，验证重试与死信队列 |
| `verify-idempotent.sh` | 向同一业务重复投递 20 条消息，验证业务只执行一次 |

> 补偿脚本会操作本机 Broker 进程和数据库测试数据，只应在本地测试环境运行。

## 已记录的关键设计

1. **先落库再发消息**：业务记录和本地消息表处于同一数据库事务，避免数据库提交成功但消息未发出。
2. **消费端不信任消息只来一次**：以唯一索引抢占业务记录，重复消息直接返回，不触发 RocketMQ 重试。
3. **CAS 控制状态迁移**：`UPDATE ... WHERE status = 0` 保证同一触达记录只有一个消费者能推进状态。
4. **定向更新代替全字段更新**：回填消息 ID 时只更新 `msg_id`，避免 `updateById` 把消费端已修改的 `status` 覆盖回旧值。
5. **顺序与幂等使用不同维度**：顺序键保证消息按序处理，`seq` 保证同一顺序键下的多条业务记录不会互相去重。
6. **补偿不是重复业务**：补偿任务允许消息重发，最终由消费端幂等兜底。
7. **traceId 跨线程不自动传播**：消息边界显式透传，消费线程用完即清理，防止线程复用造成链路串号。

## 验证结果

以下为本地测试记录，不是生产环境指标：

| 场景 | 验证方式 | 结果 |
| --- | --- | --- |
| 消费幂等 | 同一业务重复投递 20 条消息 | 20 条均到达消费者，业务仅执行 1 次 |
| 秒杀防超发 | 100 并发抢 10 张券 | 成功 10、抢光 90、重复 0、剩余库存 0 |
| 延迟消息 | 比较计划时间与消费时间 | 实测误差约 0.14 秒 |
| 顺序消息 | 同一 hashKey 连续发送 5 条消息 | 消费侧 `seq` 严格为 1 → 5 |
| 定时补偿 | 制造逾期未发送记录，由 30 秒扫描任务补发 | 记录被重新发送并由消费端处理 |

## 安全说明

- 数据库密码与 JWT 密钥只通过环境变量注入，不提供默认密钥。
- `.env` 已被 `.gitignore` 忽略，仓库只保留 `.env.example` 模板。
- 本项目仅用于本地学习验证，未配置生产级鉴权、审计、监控与部署方案。

## License

[MIT](LICENSE)
