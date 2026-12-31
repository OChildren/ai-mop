-- ============================================================
-- AI-MOP 智能营销运营平台 · 初始化脚本
-- 执行方式：容器首次启动时由 MySQL 自动执行
-- 手工执行：mysql -uroot -p < schema.sql
-- ============================================================

CREATE DATABASE IF NOT EXISTS `ai_mop`
    DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;

USE `ai_mop`;

-- ============================================================
-- 1. 用户表（存业务用户，登录用；后续可扩展为 RBAC 三表）
-- ============================================================
CREATE TABLE IF NOT EXISTS `t_user`
(
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '用户ID',
    username    VARCHAR(50)     NOT NULL COMMENT '登录账号',
    password    VARCHAR(100)    NOT NULL COMMENT 'BCrypt 加密后的密码',
    nickname    VARCHAR(50)     NOT NULL COMMENT '昵称',
    phone       VARCHAR(20)              DEFAULT NULL COMMENT '手机号',
    email       VARCHAR(100)             DEFAULT NULL COMMENT '邮箱',
    status      TINYINT         NOT NULL DEFAULT 1 COMMENT '状态 1=启用 0=禁用',
    deleted     TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除 1=已删 0=正常',
    create_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_username (username),
    KEY idx_phone (phone)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT '用户表';

-- ============================================================
-- 2. 营销活动表（M2 模块核心表）
--
-- 【面试要点】索引设计思路：
--   idx_status_time (status, create_time)
--   → 覆盖最高频查询「按状态筛选 + 按创建时间倒序分页」
--   → 联合索引遵循最左前缀原则
-- ============================================================
CREATE TABLE IF NOT EXISTS `t_activity`
(
    id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '活动ID',
    activity_name VARCHAR(100)    NOT NULL COMMENT '活动名称',
    activity_type TINYINT         NOT NULL COMMENT '类型 1=满减 2=折扣 3=赠品 4=抽奖',
    status        TINYINT         NOT NULL DEFAULT 0 COMMENT '状态 0=草稿 1=待审批 2=已通过 3=已驳回 4=进行中 5=已下线',
    start_time    DATETIME                 DEFAULT NULL COMMENT '活动开始时间',
    end_time      DATETIME                 DEFAULT NULL COMMENT '活动结束时间',
    total_stock   INT             NOT NULL DEFAULT 0 COMMENT '总库存',
    per_limit     INT             NOT NULL DEFAULT 1 COMMENT '每人限领数量',
    creator_id    BIGINT UNSIGNED NOT NULL COMMENT '创建人ID',
    audit_opinion VARCHAR(500)             DEFAULT NULL COMMENT '审批意见',
    deleted       TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除 1=已删 0=正常',
    create_time   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_status_time (status, create_time),
    KEY idx_creator (creator_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT '营销活动表';

-- ============================================================
-- 3. 优惠券领取记录表（M3 模块核心表）
--
-- 【面试要点】防超发的三道防线（数据库是最后一道）：
--   ① Redis Lua 原子扣减库存    ← 性能层
--   ② Redis Set 一人一单去重  ← 幂等层
--   ③ 本表 UNIQUE(activity_id, user_id) ← 兜底层
-- ============================================================
CREATE TABLE IF NOT EXISTS `t_coupon_record`
(
    id           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    activity_id  BIGINT UNSIGNED NOT NULL COMMENT '活动ID',
    user_id      BIGINT UNSIGNED NOT NULL COMMENT '用户ID',
    coupon_code  VARCHAR(64)     NOT NULL COMMENT '券码',
    status       TINYINT         NOT NULL DEFAULT 0 COMMENT '状态 0=未使用 1=已使用 2=已过期',
    receive_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '领取时间',
    use_time     DATETIME                 DEFAULT NULL COMMENT '使用时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_activity_user (activity_id, user_id),
    KEY idx_user_status (user_id, status),
    KEY idx_coupon_code (coupon_code)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT '优惠券领取记录';

-- ============================================================
-- 4. AI 文案生成记录表（M5 模块）
--
-- 【面试要点】为什么单独一张表而不是复用通用日志？
--   因为 AI 有「成本」属性，需要按用户/按模型/按场景做 Token 计量，
--   这是普通业务日志表无法承载的维度。
-- ============================================================
CREATE TABLE IF NOT EXISTS `t_ai_generation`
(
    id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    task_no       VARCHAR(32)     NOT NULL COMMENT '对外任务号，客户端凭此查询',
    user_id       BIGINT UNSIGNED NOT NULL COMMENT '发起用户ID',
    biz_type      VARCHAR(32)     NOT NULL COMMENT '业务类型 copywriting/rag/agent',
    model_name    VARCHAR(50)     NOT NULL COMMENT '模型名称',
    prompt_text   TEXT COMMENT '输入提示词',
    content       MEDIUMTEXT COMMENT '生成内容',
    prompt_tokens INT             NOT NULL DEFAULT 0 COMMENT '输入 Token 数',
    total_tokens  INT             NOT NULL DEFAULT 0 COMMENT '总 Token 数',
    cost_micros   BIGINT          NOT NULL DEFAULT 0 COMMENT '成本（百万分之一元，便于整数存储）',
    status        TINYINT         NOT NULL DEFAULT 0 COMMENT '状态 0=待执行 1=执行中 2=成功 3=失败',
    error_msg     VARCHAR(1000)            DEFAULT NULL COMMENT '失败原因',
    duration_ms   INT                      DEFAULT NULL COMMENT '耗时毫秒',
    create_time   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY `uk_task_no` (`task_no`),
    KEY idx_user_time (user_id, create_time),
    KEY idx_biz_status (biz_type, status)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT 'AI 生成记录';

-- ============================================================
-- 5. 操作日志表（配合 AOP 切面自动写入）
-- ============================================================
CREATE TABLE IF NOT EXISTS `t_oper_log`
(
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id     BIGINT UNSIGNED          DEFAULT NULL COMMENT '操作人ID',
    username    VARCHAR(50)              DEFAULT NULL COMMENT '操作人账号',
    module      VARCHAR(50)     NOT NULL COMMENT '模块名',
    operation   VARCHAR(50)     NOT NULL COMMENT '操作描述',
    method      VARCHAR(200)    NOT NULL COMMENT '方法签名',
    params      TEXT COMMENT '入参 JSON',
    result      TEXT COMMENT '返回值摘要',
    ip          VARCHAR(50)              DEFAULT NULL COMMENT '客户端IP',
    cost_time   BIGINT                   DEFAULT NULL COMMENT '耗时毫秒',
    success     TINYINT         NOT NULL DEFAULT 1 COMMENT '是否成功 1=是 0=否',
    error_msg   VARCHAR(1000)            DEFAULT NULL COMMENT '异常信息',
    create_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
    PRIMARY KEY (id),
    KEY idx_user_time (user_id, create_time),
    KEY idx_module (module)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT '操作日志';

-- ============================================================
-- 初始化数据：内置两个账号，方便登录调试
-- 密码统一为 admin123
-- ============================================================
INSERT INTO `t_user` (username, password, nickname, status)
VALUES ('admin', '$2a$10$N.ZOn9G6/YLFixAOPMg/h.z7pCu6v2XyFDtC4g.jIjfBMM2ZkQ3xq', '系统管理员', 1),
       ('test', '$2a$10$N.ZOn9G6/YLFixAOPMg/h.z7pCu6v2XyFDtC4g.jIjfBMM2ZkQ3xq', '测试账号', 1)
ON DUPLICATE KEY UPDATE username = username;
-- ============================================================
-- 6. 活动审批流水表
-- ============================================================
CREATE TABLE IF NOT EXISTS `t_activity_audit_log`
(
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    activity_id BIGINT UNSIGNED NOT NULL COMMENT '活动ID',
    action      TINYINT         NOT NULL COMMENT '动作 1=提交 2=通过 3=驳回 4=上线 5=下线 6=重新编辑',
    from_status TINYINT         NOT NULL COMMENT '流转前状态',
    to_status   TINYINT         NOT NULL COMMENT '流转后状态',
    opinion     VARCHAR(500)             DEFAULT NULL COMMENT '审批意见',
    auditor_id  BIGINT UNSIGNED NOT NULL COMMENT '操作人ID',
    deleted     TINYINT         NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    create_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_activity_id (activity_id),
    KEY idx_auditor_time (auditor_id, create_time)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT '活动审批流水表';
-- ============================================================
-- 7. 优惠券领取结果消息通知记录表
-- ============================================================
CREATE TABLE IF NOT EXISTS `t_coupon_received_message`
(
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    coupon_id       BIGINT UNSIGNED NOT NULL COMMENT '券记录ID',
    activity_id     BIGINT UNSIGNED NOT NULL COMMENT '活动ID',
    user_id         BIGINT UNSIGNED          DEFAULT NULL COMMENT '用户ID',
    coupon_code     VARCHAR(200) COMMENT '券码',
    receive_time    DATETIME                 DEFAULT NULL COMMENT '领取时间',
    status          TINYINT         NOT NULL DEFAULT 0 COMMENT '状态 0=待重发 1=已成功 2=已放弃',
    retry_count     INT             NOT NULL DEFAULT 0 COMMENT '已重试次数',
    next_retry_time DATETIME                 DEFAULT NULL COMMENT '下次重试时间',
    create_time     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_status_retry (status, next_retry_time) -- ★ 定时任务按这个扫
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT '优惠券领取结果消息通知记录表';
-- 【为什么幂等键选 coupon_id 而不是 msgId】
-- msgId 只能挡住"同一条消息"被重投。
-- 但 D2 的补偿表重发会产生【新 msgId】的同一条业务消息 → msgId 挡不住。
-- coupon_id 是业务主键，任何来源的重复都指向同一个 coupon_id → 才能真正兜住。
--
-- 【为什么 unique 而不是"先查再插"]
-- "先查后插"存在检查-执行竞态：两个线程同时查到 null → 都执行业务 → 业务做了两次。
-- 唯一索引让 DB 做【原子判定】：insert 要么成功要么冲突，不需要先查。

CREATE TABLE IF NOT EXISTS `t_coupon_notify_log`
(
    id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    coupon_id     BIGINT UNSIGNED NOT NULL COMMENT '券ID —— ★幂等键',
    user_id       BIGINT UNSIGNED          DEFAULT NULL COMMENT '用户ID',
    coupon_code   VARCHAR(64)              DEFAULT NULL COMMENT '券码',
    msg_id        VARCHAR(128)             DEFAULT NULL COMMENT 'MQ消息ID 仅便于排查不参与幂等',
    notify_status TINYINT         NOT NULL DEFAULT 0 COMMENT '通知状态 0=已处理 1=处理中 2=处理失败',
    create_time   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_coupon_id (coupon_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT '优惠券领取通知消费记录表（幂等表）';

-- ==================== D4：营销触达记录表 ====================
--
-- 【业务场景】活动开始前 N 分钟给已预约用户发提醒（延迟消息），
--            活动开始/结束时发通知（顺序消息）。
--
-- 【两个索引的分工】
--   uk_activity_user_type → 幂等：同一活动同一用户同一类型只建一条触达记录
--                           （D3 幂等模式的延续，只是幂等键升级为复合键）
--   idx_plan_status       → 定时任务按「计划触发时刻 + 状态」扫描待触发的记录
--                           （兜底：Broker 侧延迟消息可能因未持久化级别而丢失）
--
-- 【为什么 plan_time 必须落表】
--   延迟消息是「Broker 到点才投递」，但表里的记录才是真实数据源。
--   如果只靠 Broker 的延迟消息，Broker 挂了消息就没了 —— 和 D2 强调的
--   「补偿表能救发送失败，但救不了 Broker 内部丢失」是同一个道理。
CREATE TABLE IF NOT EXISTS `t_activity_touchpoint`
(
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    activity_id BIGINT UNSIGNED NOT NULL COMMENT '活动ID',
    user_id     BIGINT UNSIGNED NOT NULL COMMENT '用户ID',
    touch_type  VARCHAR(32)     NOT NULL COMMENT '触达类型 PREPARE=开始前提醒 START=开始通知 END=结束通知',
    seq         INT             NOT NULL DEFAULT 1 COMMENT '序号 顺序消息每条独立一行 延迟消息固定为1',
    plan_time   DATETIME        NOT NULL COMMENT '计划触发时刻',
    send_time   DATETIME                 DEFAULT NULL COMMENT '实际发送时刻',
    status      TINYINT         NOT NULL DEFAULT 0 COMMENT '状态 0=待触发 1=已触发 2=已取消',
    msg_id      VARCHAR(128)             DEFAULT NULL COMMENT 'MQ消息ID 仅便于排查不参与幂等',
    create_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    -- ★ 幂等键带 seq：顺序消息的每一条都是独立触达动作，必须各自占一行。
    --   若只用 (activity_id,user_id,touch_type)，5 条顺序消息挤成 1 行，
    --   消费端 CAS 把 status 0→1 后，后 4 条全被判为重复 → 顺序验证失效。
    UNIQUE KEY uk_activity_user_seq (activity_id, user_id, touch_type, seq),
    KEY idx_plan_status (plan_time, status)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4 COMMENT '活动营销触达记录表（延迟消息+顺序消息）';


-- ==================== Agent执行步骤轨迹 ====================
CREATE TABLE IF NOT EXISTS `t_agent_trace`
(
    id                BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    trace_id          VARCHAR(64)     NOT NULL COMMENT '请求链路ID，与响应里 traceId 一致',
    question          VARCHAR(1000)   NOT NULL COMMENT '用户问题（每行冗余，便于按问题检索）',
    step_no           INT             NOT NULL COMMENT '第几轮模型调用（从1开始）',
    step_type         VARCHAR(16)     NOT NULL COMMENT 'CHAT=模型调用 / TOOL=工具执行',
    tool_name         VARCHAR(64)              DEFAULT NULL COMMENT '工具名，仅TOOL',
    tool_call_id      VARCHAR(64)              DEFAULT NULL COMMENT '模型给的调用id，仅TOOL',
    arguments         TEXT                     COMMENT '模型给的原始参数字符串，仅TOOL',
    result            TEXT                     COMMENT 'CHAT=助手文本 / TOOL=工具结果',
    prompt_tokens     INT             NOT NULL DEFAULT 0 COMMENT '输入token，仅CHAT',
    completion_tokens INT             NOT NULL DEFAULT 0 COMMENT '输出token，仅CHAT',
    cost_ms           INT             NOT NULL COMMENT '本步耗时毫秒',
    create_time       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_trace (trace_id, id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT 'Agent执行步骤轨迹';
