package com.aimop.ai.rag.splitter;

import com.aimop.ai.rag.DocumentChunk;
import jodd.util.StringUtil;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Component
public class ParagraphChunkSplitter implements ChunkSplitter {

    private static final int MAX_SIZE = 500;

    /** 段落边界，优先于句子边界 */
    private static final String PARAGRAPH_DELIMITER = "\n\n";

    /** 句子边界，全部是单字符，切点 = 位置 + 1 */
    private static final List<String> SENTENCE_DELIMITERS =
            List.of("\n", ".", "!", "?", ";", "！", "？", "；", "。");

    @Override
    public List<DocumentChunk> split(String docId, String source, String text) {
        if (StringUtil.isBlank(docId)) {
            log.warn("traceId={} | 参数[docId]不能为空", MDC.get("traceId"));
            return List.of();
        }
        if (StringUtil.isBlank(source)) {
            log.warn("traceId={} | 参数[source]不能为空", MDC.get("traceId"));
            return List.of();
        }
        if (StringUtil.isBlank(text)) {
            log.warn("traceId={} | 参数[text]不能为空", MDC.get("traceId"));
            return List.of();
        }

        List<String> units = toUnits(normalize(text));
        List<DocumentChunk> chunks = new ArrayList<>();
        StringBuilder buffer = new StringBuilder();
        int seq = 0;

        for (String unit : units) {
            if (unit.isEmpty()) {
                continue;
            }
            // 装不下就先落一块，再把当前单元放进清空后的 buffer
            if (buffer.length() > 0 && buffer.length() + unit.length() > MAX_SIZE) {
                chunks.add(buildChunk(docId, source, seq++, buffer));
                buffer.setLength(0);
            }
            buffer.append(unit);
        }
        if (buffer.length() > 0) {
            chunks.add(buildChunk(docId, source, seq, buffer));
        }
        return chunks;
    }

    private DocumentChunk buildChunk(String docId, String source, int seq, StringBuilder buffer) {
        return new DocumentChunk(docId + "#" + seq, docId, source, seq, buffer.toString());
    }

    /**
     * 统一换行符、压缩连续空行、去掉首尾空白
     */
    private String normalize(String text) {
        return text.replace("\r\n", "\n")
                .replace('\r', '\n')
                .replaceAll("\\n{3,}", "\n\n")
                .strip();
    }

    /**
     * 按语义边界把文本切成不超过 MAX_SIZE 的单元，顺序与原文一致
     */
    private List<String> toUnits(String text) {
        List<String> units = new ArrayList<>();
        String remaining = text;

        while (remaining.length() > MAX_SIZE) {
            int cut = findCutPoint(remaining);
            String unit = remaining.substring(0, cut).strip();
            if (!unit.isEmpty()) {
                units.add(unit);
            }
            remaining = remaining.substring(cut);
        }
        if (!remaining.isBlank()) {
            units.add(remaining.strip());
        }
        return units;
    }

    /**
     * 在窗口 [0, MAX_SIZE] 内找切点，返回值恒在 1..MAX_SIZE 之间，保证循环前进
     */
    private int findCutPoint(String text) {
        // 一级：窗口内最后一个段落边界，切点包含本文与换行
        int paragraphPos = text.lastIndexOf(PARAGRAPH_DELIMITER, MAX_SIZE - PARAGRAPH_DELIMITER.length());
        if (paragraphPos > 0) {
            return paragraphPos + PARAGRAPH_DELIMITER.length();
        }

        // 二级：窗口内最后一个句子边界
        int sentenceCut = -1;
        for (String delimiter : SENTENCE_DELIMITERS) {
            int pos = text.lastIndexOf(delimiter, MAX_SIZE - 1);
            // pos == 0 说明整段只有开头一个符号，切下去会得到 1 个字的碎块，忽略它走硬切
            if (pos > 0 && pos + 1 > sentenceCut) {
                sentenceCut = pos + 1;
            }
        }
        if (sentenceCut > 1) {
            return sentenceCut;
        }

        // 三级：窗口内没有任何边界，硬切
        return MAX_SIZE;
    }
}
