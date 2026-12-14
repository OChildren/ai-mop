package com.aimop.ai.rag.model;

import java.util.List;
import java.util.Set;

public record RagAnswer(String answer, List<String> citedChunkIds, String confidence) {


    public RagAnswer {
        if (answer == null) {
            answer = "";
        }
        if (citedChunkIds == null) {
            citedChunkIds = List.of();
        }
        if (confidence == null) {
            confidence = "LOW";
        }
        citedChunkIds = List.copyOf(citedChunkIds);
    }

    /**
     * 过滤掉模型编造的 id，只保留白名单内的
     */
    public List<String> validCitations(Set<String> allowedChunkIds) {
        if (allowedChunkIds == null || allowedChunkIds.isEmpty()) {
            return List.of();
        }
        return citedChunkIds.stream().filter(allowedChunkIds::contains).toList();
    }

    /**
     * 后端兜底判据：有有效引用 + 不是 LOW，才采信模型答案
     */
    public boolean isGrounded(Set<String> allowedChunkIds) {
        return !validCitations(allowedChunkIds).isEmpty() && !isLowConfidence();
    }

    /**
     * 宽进严判：认不出的 confidence 一律当 LOW
     */
    public boolean isLowConfidence() {
        return !"HIGH".equals(confidence) && !"MEDIUM".equals(confidence);
    }
}
