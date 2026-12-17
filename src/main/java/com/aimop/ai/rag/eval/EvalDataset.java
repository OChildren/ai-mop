package com.aimop.ai.rag.eval;

import java.util.List;

public record EvalDataset() {

    public static final List<EvalCase> CASES = List.of(
            new EvalCase(
                    "F1",
                    "FACT",
                    "登录页用什么接口？",
                    List.of("POST /api/v1/auth/login"),
                    List.of("POST /api/v1/auth/login"),
                    true),
            new EvalCase(
                    "F2",
                    "FACT",
                    "密码为什么不能用 MD5？",
                    List.of("BCrypt", "彩虹表"),
                    List.of("BCrypt"),
                    true),
            new EvalCase(
                    "F3",
                    "FACT",
                    "库存预扣怎么保证原子性？",
                    List.of("Lua", "Lua 脚本", "原子扣减"),
                    List.of("Lua"),
                    true),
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
                    List.of("幂等", "唯一索引", "去重表"),
                    List.of("幂等"),
                    true),
            new EvalCase(
                    "M1",
                    "MULTI",
                    "双 token 和链路追踪分别怎么设计？",
                    List.of("tokenType", "traceId"),
                    List.of("tokenType", "traceId"),
                    true),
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
                    false)
    );
}
