package com.aimop.ai.rag;

public record DocumentChunk(
        String chunkId,
        String docId,
        String source,
        int seq,
        String content
) {}
