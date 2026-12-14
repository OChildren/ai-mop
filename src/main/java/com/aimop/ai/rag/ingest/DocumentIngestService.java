package com.aimop.ai.rag.ingest;

import com.aimop.ai.rag.DocumentChunk;
import com.aimop.ai.rag.embedding.EmbeddingProvider;
import com.aimop.ai.rag.splitter.ChunkSplitter;
import com.aimop.ai.rag.store.VectorStore;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class DocumentIngestService {

    private final ChunkSplitter chunkSplitter;
    private final EmbeddingProvider embeddingProvider;
    private final VectorStore vectorStore;

    public DocumentIngestService(ChunkSplitter chunkSplitter, EmbeddingProvider embeddingProvider, VectorStore vectorStore) {
        this.chunkSplitter = chunkSplitter;
        this.embeddingProvider = embeddingProvider;
        this.vectorStore = vectorStore;
    }

    /**
     * 返回实际切割后的块数
     *
     * @param docId  文本编码
     * @param source 文件名称
     * @param text   文件内容
     * @return 切割了多少块
     */
    public int ingest(String docId, String source, String text) {
        if (text == null || text.isBlank()){
            return 0;
        }
        List<DocumentChunk> chunks = chunkSplitter.split(docId, source, text);
        for (DocumentChunk documentChunk : chunks){
            vectorStore.add(documentChunk, embeddingProvider.embed(documentChunk.content()));
        }
        return chunks.size();
    }
}
