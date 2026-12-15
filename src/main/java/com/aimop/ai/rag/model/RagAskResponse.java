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
    public record Hit(String chunkId, String source, double score) {
    }
}
