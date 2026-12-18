package com.aimop.ai.rag.store;

import com.aimop.ai.rag.DocumentChunk;
import com.aimop.common.exception.BizException;
import com.aimop.common.result.ResultCode;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Slf4j
@Component
public class InMemoryVectorStore implements VectorStore {

    private record Entry(DocumentChunk chunk, float[] vector) {
    }

    // 测试过程中用来暂存向量和文本内容关系的list
    private final List<Entry> entries = new ArrayList<>();
    // 第一次 add 时确定，之后校验一致
    private int dimension = -1;

    @Override
    public void add(DocumentChunk documentChunk, float[] vector) {
        if (documentChunk == null) {
            log.warn("traceId={} | documentChunk不能为空", MDC.get("traceId"));
            throw new BizException(ResultCode.PARAM_INVALID, "documentChunk不能为空");
        }
        if (vector == null) {
            log.warn("traceId={} | vector不能为空", MDC.get("traceId"));
            throw new BizException(ResultCode.PARAM_INVALID, "vector不能为空");
        }
        if (dimension == -1) {
            dimension = vector.length;
        } else if (dimension != vector.length) {
            log.warn("traceId={} | vector与dimension不相等", MDC.get("traceId"));
            throw new BizException(ResultCode.PARAM_INVALID, "vector与dimension不相等");
        }
        float[] tempVector = vector.clone();
        entries.add(new Entry(documentChunk, tempVector));
    }

    @Override
    public List<SearchHit> search(float[] queryVector, int k) {
        //  做好防御
        if (k <= 0 || entries.isEmpty() || queryVector == null || queryVector.length != dimension) {
            return List.of();
        }
        List<SearchHit> searchHits = new ArrayList<>();
        for (Entry e : entries) {
            double source = cosine(queryVector, e.vector);
            searchHits.add(new SearchHit(e.chunk, source));
        }
        searchHits.sort(Comparator.comparingDouble(SearchHit::score).reversed());
        if (searchHits.size() < k) {
            return searchHits;
        }
        return searchHits.subList(0, k);
    }

    /**
     * 余弦相似度：dot / (|A| * |B|)，任一模长为 0 返回 0.0
     */
    private double cosine(float[] a, float[] b) {
        double dot = 0.0;
        double sumA = 0.0;
        double sumB = 0.0;
        for (int i = 0; i < a.length; i++) {
            dot += (double) a[i] * b[i];
            sumA += (double) a[i] * a[i];
            sumB += (double) b[i] * b[i];
        }
        final double eps = 1e-12;
        if (sumA < eps || sumB < eps) {
            return 0.0;
        }
        return dot / (Math.sqrt(sumA) * Math.sqrt(sumB));

    }

    @Override
    public int size() {
        return entries.size();
    }

    @Override
    public String contentOf(String chunkId) {
        if (chunkId == null) {
            return "";
        }
        for (Entry e : entries) {
            if (chunkId.equals(e.chunk().chunkId())) {
                return e.chunk().content();
            }
        }
        return "";
    }

    @Override
    public List<DocumentChunk> chunks() {
        List<DocumentChunk> chunks = new ArrayList<>();
        for (Entry e : entries){
            chunks.add(e.chunk);
        }
        return chunks;
    }

}
