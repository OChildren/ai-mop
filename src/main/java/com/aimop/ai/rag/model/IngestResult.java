package com.aimop.ai.rag.model;

import java.util.List;

public record IngestResult(
        int docCount,
        int chunkCount,
        int storeSize,
        List<DocSummary> docs
) {
    public record DocSummary(String docId, String source, int chunks) {
    }
}
