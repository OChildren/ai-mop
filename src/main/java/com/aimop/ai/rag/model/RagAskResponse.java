package com.aimop.ai.rag.model;

import java.util.List;

public record RagAskResponse(
        String answer,
        //  有效引用
        List<String> citedChunkIds,
        String confidence,
        boolean grounded,
        // 本次召回的块，便于排查
        List<Hit> hits,
        String model,
        int promptTokens,
        int completionTokens,
        boolean degraded
) {
    public record Hit(
            String chunkId,   // 块编号，白名单比对用
            String source,    // 来源文件名（带 .md）
            double score,     // 检索分：vector=余弦 / keyword=BM25 / hybrid=RRF
            int seq,          // 该文档内第几块，从 0 开始
            String content    // 块正文全文（切片器保证 ≤500 字，不截断）
    ) {
    }
}
