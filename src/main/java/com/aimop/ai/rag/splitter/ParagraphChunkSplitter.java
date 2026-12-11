package com.aimop.ai.rag.splitter;

import com.aimop.ai.rag.DocumentChunk;
import jodd.util.StringUtil;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Slf4j
@Component
public class ParagraphChunkSplitter implements ChunkSplitter {

    private static final int MAX_SIZE = 500;

    /** 相邻块的重叠上限：下一块开头重复上一块尾部的若干完整单元 */
    private static final int OVERLAP = 80;

    /** 重叠区不能超过半块，否则下一块一半以上是复制内容，两块向量几乎相同 */
    private static final int MAX_CARRY_SIZE = MAX_SIZE / 2;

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
        // 本块已装入的单元：保留单元边界，才能按边界裁出 overlap
        List<String> current = new ArrayList<>();
        int currentLen = 0;
        int seq = 0;

        for (String unit : units) {
            if (unit.isEmpty()) {
                continue;
            }
            // 装不下就先落一块，再裁出尾部单元作为下一块的开头
            if (currentLen > 0 && currentLen + unit.length() > MAX_SIZE) {
                chunks.add(buildChunk(docId, source, seq++, current));
                current = carryOver(current, unit.length());
                currentLen = sumLength(current);
            }
            // 必须在 if 外面：flush 之后当前单元一定要装进新块
            current.add(unit);
            currentLen += unit.length();
        }
        if (!current.isEmpty()) {
            chunks.add(buildChunk(docId, source, seq, current));
        }
        return chunks;
    }

    /**
     * 从 current 尾部裁出若干完整单元，作为下一块的开头。
     * 三条约束：下一块不能超重、重叠区不超过半块、只按单元边界裁。
     */
    private List<String> carryOver(List<String> current, int nextUnitLen) {
        List<String> carry = new ArrayList<>();
        int total = 0;
        for (int i = current.size() - 1; i >= 0; i--) {
            String unit = current.get(i);
            int len = unit.length();
            // 加上这个单元后：下一块会超重，或者重叠区会超过半块
            if (total + len + nextUnitLen > MAX_SIZE || total + len > MAX_CARRY_SIZE) {
                break;
            }
            carry.add(unit);
            total += len;
            if (total >= OVERLAP) {
                break;
            }
        }
        // 上面是倒序收集，还原成原文顺序
        Collections.reverse(carry);
        return carry;
    }

    private int sumLength(List<String> units) {
        int total = 0;
        for (String unit : units) {
            total += unit.length();
        }
        return total;
    }

    /**
     * 块内容 = 单元按原文顺序直接拼接（单元已 strip，段落换行不再保留）
     */
    private DocumentChunk buildChunk(String docId, String source, int seq, List<String> units) {
        return new DocumentChunk(docId + "#" + seq, docId, source, seq, String.join("", units));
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
     * 按语义边界切成「段落级 / 句子级」的细单元，顺序与原文一致。
     * 这里不再攒到 MAX_SIZE —— 打包是 split 的职责，单元越细，overlap 才有东西可裁。
     */
    private List<String> toUnits(String text) {
        List<String> units = new ArrayList<>();
        for (String block : text.split("\n\n")) {
            String paragraph = block.strip();
            if (paragraph.isEmpty()) {
                continue;
            }
            // 段落不长，整段作为一个单元
            if (paragraph.length() <= MAX_SIZE) {
                units.add(paragraph);
                continue;
            }
            // 段落超长，按句子切开
            int start = 0;
            for (int i = 0; i < paragraph.length(); i++) {
                if (isSentenceEnd(paragraph.charAt(i))) {
                    addUnit(units, paragraph.substring(start, i + 1));
                    start = i + 1;
                }
            }
            addUnit(units, paragraph.substring(start));
        }
        return units;
    }

    /**
     * 收下一个单元；单句仍然超过 MAX_SIZE（无标点的长文本）时硬切兜底
     */
    private void addUnit(List<String> units, String raw) {
        String unit = raw.strip();
        while (unit.length() > MAX_SIZE) {
            int cut = findCutPoint(unit);
            String head = unit.substring(0, cut).strip();
            if (!head.isEmpty()) {
                units.add(head);
            }
            unit = unit.substring(cut).strip();
        }
        if (!unit.isEmpty()) {
            units.add(unit);
        }
    }

    private boolean isSentenceEnd(char c) {
        return c == '。' || c == '！' || c == '？' || c == '；' || c == '\n'
                || c == '.' || c == '!' || c == '?' || c == ';';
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
