package com.aimop.ai.rag.store;

import com.aimop.ai.rag.DocumentChunk;

public record SearchHit(
        DocumentChunk documentChunk,
        double score
) {
}
