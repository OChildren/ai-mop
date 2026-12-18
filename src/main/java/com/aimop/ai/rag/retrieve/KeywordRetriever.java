package com.aimop.ai.rag.retrieve;

import com.aimop.ai.rag.DocumentChunk;
import com.aimop.ai.rag.store.SearchHit;
import com.aimop.ai.rag.store.VectorStore;
import org.springframework.stereotype.Component;

import java.util.*;

@Component
public class KeywordRetriever implements Retriever {

    // 词频饱和系数：词出现再多分也不会无限涨
    private static final double K1 = 1.5D;
    // 长度归一化系数：越长的块越吃亏
    private static final double B = 0.75D;

    private final VectorStore vectorStore;

    public KeywordRetriever(VectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }

    /**
     * 无状态现算：每次从 vectorStore.chunks() 拿全量块算 BM25（894 块毫秒级，够用）
     */
    @Override
    public List<SearchHit> retrieve(String question, int topK) {
        List<DocumentChunk> chunks = vectorStore.chunks();
        if (question == null || question.isBlank() || chunks.isEmpty()) {
            return List.of();
        }
        List<String> queryTokens = tokenize(question);
        //  去重保序
        List<String> tokens = new ArrayList<>(new LinkedHashSet<>(queryTokens));
        // 3. 每块算一次 tokenize(content)，存成 List<List<String>> 和 docLen 数组；N = 块数
        List<List<String>> docTokens = new ArrayList<>();
        // N = 全库块数 894
        int n = chunks.size();
        int[] docLen = new int[n];
        int sumDoclen = 0;
        for (int d = 0; d < n; d++) {
            List<String> temp = tokenize(chunks.get(d).content());
            docTokens.add(temp);
            docLen[d] = temp.size();
            sumDoclen += temp.size();
        }
        // 4. avgdl = 所有块的 docLen 之和 / N
        double avgdl = (double) sumDoclen / n;
        // 5. 对每个 query token 算 df（包含它的块数），idf = ln(1 + (N - df + 0.5) / (df + 0.5))
        // key：查询词
        // value：该查询词的 idf
        Map<String, Double> idfMap = new HashMap<>();

        for (String queryToken : tokens) {
            int df = 0;
            for (List<String> docTokenList : docTokens) {
                if (docTokenList.contains(queryToken)) {
                    df++;
                }
            }
            double idf = Math.log(
                    1.0 + (n - df + 0.5) / (df + 0.5)
            );
            idfMap.put(queryToken, idf);
        }
        // 6. 对每块累加 score：tf = 该 token 在该块 token 列表里的出现次数
        //    score += idf * tf * (K1 + 1) / (tf + K1 * (1 - B + B * docLen / avgdl))
        double[] scores = new double[n];
        for (int d = 0; d < n; d++) {
            List<String> docTokenList = docTokens.get(d);
            // 长度归一化项只和块自身有关，每块算一次
            double norm = K1 * (1 - B + B * docLen[d] / avgdl);
            double score = 0.0;
            for (String queryToken : tokens) {
                int tf = 0;
                for (String t : docTokenList) {
                    if (t.equals(queryToken)) {
                        tf++;
                    }
                }
                if (tf == 0) {
                    continue;
                }
                score += idfMap.get(queryToken) * tf * (K1 + 1) / (tf + norm);
            }
            scores[d] = score;
        }
        // 7. 只留 score > 0 的块，按 score 降序取前 topK，包成 new SearchHit(chunk, score)
        List<SearchHit> hits = new ArrayList<>();
        for (int d = 0; d < n; d++) {
            if (scores[d] > 0) {
                hits.add(new SearchHit(chunks.get(d), scores[d]));
            }
        }
        hits.sort(Comparator.comparingDouble(SearchHit::score).reversed());
        // 8. 没有 token 命中返回 List.of()
        if (hits.isEmpty() || topK <= 0) {
            return List.of();
        }
        return hits.size() <= topK ? hits : new ArrayList<>(hits.subList(0, topK));
    }

    /**
     * 切词（中文没空格，不能按空格 split）：
     * 先转小写，再顺序扫字符：
     * - 连续 [a-z0-9_./-] 的串整段当一个 token（如 x-idempotent-key、text/event-stream、content-type），长度 < 2 丢弃
     * - 连续汉字的段切成相邻两字 bigram：如「幂等键」→ 幂等、等键；段只有 1 个字就保留该单字
     * - 其他字符（空格、标点、问号等）当分隔符跳过
     */
    private List<String> tokenize(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        //  转小写
        String lower = text.toLowerCase();
        List<String> tokens = new ArrayList<>();

        int i = 0;
        int n = lower.length();
        //  扫字符
        while (i < n) {
            char ch = lower.charAt(i);

            // 1. 连续的 [a-z0-9_./-] 作为一个 token
            if (isAsciiTokenChar(ch)) {
                int start = i;
                //  是否连续
                while (i < n && isAsciiTokenChar(lower.charAt(i))) {
                    i++;
                }
                //  连续的作为1个token 并截取
                String token = lower.substring(start, i);
                if (token.length() >= 2) {
                    tokens.add(token);
                }
                continue;
            }

            // 2. 连续汉字
            if (isCjk(ch)) {
                int start = i;
                while (i < n && isCjk(lower.charAt(i))) {
                    i++;
                }

                String hanSegment = lower.substring(start, i);

                if (hanSegment.length() == 1) {
                    tokens.add(hanSegment);
                } else {
                    // 相邻两字 bigram
                    for (int j = 0; j + 1 < hanSegment.length(); j++) {
                        tokens.add(hanSegment.substring(j, j + 2));
                    }
                }
                continue;
            }

            // 3. 其他字符作为分隔符
            i++;
        }

        return tokens;
    }

    //  判断字符所处的ASCII码是否是 a-z 0-9 或指定字符
    private boolean isAsciiTokenChar(char c) {
        return (c >= 'a' && c <= 'z')
                || (c >= '0' && c <= '9')
                || c == '_'
                || c == '.'
                || c == '/'
                || c == '-';
    }

    //  是否是汉字
    private boolean isCjk(char c) {
        return c >= '\u4E00' && c <= '\u9FFF';
    }

}
