package com.aimop.ai.rag.eval;

import java.util.List;

/**
 * 评测用例：一道题 + 这道题的人工标准答案（评测的输入）。
 *
 * <p>两个关键词列表的区别：expectChunkKeywords 判【检索层】——看召回块正文里有没有答案；
 * expectAnswerKeywords 判【生成层】——看模型回答里有没有答案。两者都是期望值。
 *
 * @param id                    题号，报告里定位用，如 F1
 * @param type                  题型，决定通过标准；FACT/PARAPHRASE/MULTI/NEGATIVE
 * @param question              送进 ask 的问题原文
 * @param expectChunkKeywords   答案块正文里该出现的词，任一命中即算该块含答案；负例 List.of()
 * @param expectAnswerKeywords  模型回答里该出现的词；负例 List.of()
 * @param expectGrounded        这题的答案该不该被采信，正例 true、负例 false
 */
public record EvalCase(
        String id,
        String type,
        String question,
        List<String> expectChunkKeywords,
        List<String> expectAnswerKeywords,
        boolean expectGrounded
) {}

