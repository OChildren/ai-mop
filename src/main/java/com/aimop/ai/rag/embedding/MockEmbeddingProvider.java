package com.aimop.ai.rag.embedding;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

@Slf4j
@Component
@ConditionalOnProperty(name="embedding.provider", havingValue="mock", matchIfMissing=true)
public class MockEmbeddingProvider implements EmbeddingProvider {

    private static final int DIM = 128;


    @Override
    public int dimension() {
        return DIM;
    }

    @Override
    public float[] embed(String text) {
        //  为空时固定为空向量
        float[] resultFloats = new float[DIM];
        if (text == null || text.isBlank()) {
            return resultFloats;
        }
        //  用确定性哈希填满 DIM 个浮点分量（同样的文本必须得到同样的数组）
        Random random = new Random(text.hashCode());
        for (int i = 0; i < DIM; i++) {
            resultFloats[i] = random.nextFloat() * 2 - 1;
        }
        //  归一化处理:分量/模长 模长=各个分量平方和开根号
        //  先算模长
        double sum = 0.0;
        for (float f : resultFloats) {
            sum += (double) f * f;
        }
        //  这是模长
        double norm =  Math.sqrt(sum);
        if (norm == 0.0) {
            return resultFloats;
        }
        for (int i = 0; i < DIM; i++) {
            resultFloats[i] = resultFloats[i] / (float) norm;
        }
        return resultFloats;
    }

    @Override
    public String name() {
        return "mock";
    }

    @Override
    public List<float[]> embedBatch(List<String> texts) {
        if (texts == null || texts.isEmpty()) {
            return List.of();
        }
        List<float[]> result = new ArrayList<>(texts.size());
        for (String text : texts) {
            result.add(embed(text));
        }
        return result;
    }
}
