package com.aimop.ai.rag.eval;

import java.util.List;

/**
 * 评测用例集：20 题，按题型分组。
 *
 * <p>分组：FACT 8（精确事实，考字面专名）、PARAPHRASE 6（同义改写，只考语义）、
 * MULTI 3（跨块，answerHit 用 allMatch）、NEGATIVE 3（库里没有答案，考拒答）。
 *
 * <p>关键词均用项目切片器扫过 docs/ 全库 894 块核对过命中块数，
 * 括号内为该词在全库的命中块数，用于判断标注是否过窄/过宽。
 */
public record EvalDataset() {

    public static final List<EvalCase> CASES = List.of(
            // ===================== FACT：精确事实（8） =====================
            new EvalCase(
                    "F1",
                    "FACT",
                    "登录页用什么接口？",
                    List.of("POST /api/v1/auth/login"),          // 2 块
                    List.of("POST /api/v1/auth/login"),
                    true),
            new EvalCase(
                    "F2",
                    "FACT",
                    "密码为什么不能用 MD5？",
                    List.of("BCrypt", "彩虹表"),                 // 23 / 6 块
                    List.of("BCrypt"),
                    true),
            new EvalCase(
                    "F3",
                    "FACT",
                    "库存预扣怎么保证原子性？",
                    List.of("Lua", "Lua 脚本", "原子扣减"),        // 89 / 23 / 21 块
                    List.of("Lua"),
                    true),
            new EvalCase(
                    "F4",
                    "FACT",
                    "幂等接口用哪个请求头传递幂等键？",
                    List.of("X-Idempotent-Key"),                 // 1 块
                    List.of("X-Idempotent-Key"),
                    true),
            new EvalCase(
                    "F5",
                    "FACT",
                    "流式接口的响应 Content-Type 是什么？",
                    List.of("text/event-stream"),                // 2 块
                    List.of("text/event-stream"),
                    true),
            new EvalCase(
                    "F6",
                    "FACT",
                    "Boot 3 里 Redisson 要排除哪个依赖、换成哪个？",
                    List.of("redisson-spring-data-33"),          // 2 块
                    List.of("redisson-spring-data-33"),
                    true),
            new EvalCase(
                    "F7",
                    "FACT",
                    "错误码 4xxxx 段表示哪类异常？",
                    List.of("4xxxx"),                            // 2 块
                    List.of("限流熔断", "限流"),
                    true),
            new EvalCase(
                    "F8",
                    "FACT",
                    "死信消息的 topic 名是什么格式？",
                    List.of("%DLQ%"),                            // 14 块
                    List.of("%DLQ%"),
                    true),

            // ===================== PARAPHRASE：同义改写（6） =====================
            new EvalCase(
                    "P1",
                    "PARAPHRASE",
                    "登录接口的安全设计要注意什么？",
                    List.of("BCrypt", "彩虹表"),
                    List.of("BCrypt"),
                    true),
            new EvalCase(
                    "P2",
                    "PARAPHRASE",
                    "消息重复消费怎么防？",
                    List.of("幂等", "唯一索引", "去重表"),          // 111 / 75 / 2 块
                    List.of("幂等"),
                    true),
            new EvalCase(
                    "P3",
                    "PARAPHRASE",
                    "查一个不存在的活动 ID，每次请求都打到数据库，怎么办？",
                    List.of("空值缓存", "布隆过滤器"),              // 27 / 8 块
                    List.of("空值缓存", "空值", "布隆"),
                    true),
            new EvalCase(
                    "P4",
                    "PARAPHRASE",
                    "消息一直消费失败，重试到上限之后去哪儿了？",
                    List.of("死信队列", "%DLQ%"),                  // 14 / 14 块
                    List.of("死信"),
                    true),
            new EvalCase(
                    "P5",
                    "PARAPHRASE",
                    "为什么用 Redisson 做分布式锁，不自己手写？",
                    List.of("看门狗", "续期"),                     // 原含 Redisson 太宽，导言块也出现→假阳性
                    List.of("看门狗", "续期"),
                    true),
            new EvalCase(
                    "P6",
                    "PARAPHRASE",
                    "缓存正好过期那一瞬间大量并发打进来，怎么只让一个请求去查库？",
                    List.of("互斥锁", "双重检查"),                  // 13 / 9 块
                    List.of("互斥锁", "双重检查", "逻辑过期"),
                    true),

            // ===================== MULTI：跨块综合（3） =====================
            new EvalCase(
                    "M1",
                    "MULTI",
                    "双 token 和链路追踪分别怎么设计？",
                    List.of("tokenType", "traceId"),              // 17 / 123 块
                    List.of("tokenType", "traceId"),
                    true),
            new EvalCase(
                    "M2",
                    "MULTI",
                    "缓存穿透和缓存击穿分别怎么解决？",
                    List.of("空值缓存", "互斥锁"),                  // 27 / 13 块
                    List.of("空值", "互斥锁"),                     // 原「空值缓存」与模型措辞「缓存空值」词序不同→假阴性
                    true),
            new EvalCase(
                    "M3",
                    "MULTI",
                    "AI 异步任务的状态怎么防止被并发覆盖，任务卡住又怎么发现？",
                    List.of("CAS", "超时扫描"),                    // 36 / 12 块
                    List.of("CAS", "超时扫描"),
                    true),

            // ===================== NEGATIVE：库里没有（3） =====================
            new EvalCase(
                    "N1",
                    "NEGATIVE",
                    "今天杭州天气怎么样",
                    List.of(),
                    List.of(),
                    false),
            new EvalCase(
                    "N2",
                    "NEGATIVE",
                    "公司年假有几天",
                    List.of(),
                    List.of(),
                    false),
            new EvalCase(
                    "N3",
                    "NEGATIVE",
                    "公司差旅报销的标准是多少？",                   // 「报销」全库 0 块
                    List.of(),
                    List.of(),
                    false)
    );
}
