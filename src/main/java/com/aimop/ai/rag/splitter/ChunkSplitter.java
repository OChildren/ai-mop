package com.aimop.ai.rag.splitter;

import com.aimop.ai.rag.DocumentChunk;

import java.util.List;

public interface ChunkSplitter {
    List<DocumentChunk> split(String docId, String source, String text);
}
