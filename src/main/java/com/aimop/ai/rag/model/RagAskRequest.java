package com.aimop.ai.rag.model;

public record RagAskRequest(
        String question,
        Integer topK
) {
}
