package com.aimop.ai.agent.tool;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

@Slf4j
@Component
public class TextLengthTool implements AgentTool{
    @Override
    public String name() {
        return "text_length";
    }

    @Override
    public String description() {
        return "统计传入文本的字符数，只返回数字结果，不返回原文";
    }

    @Override
    public String parametersSchema() {
        return """
                {"type":"object","properties":{"text":{"type":"string","description":"要统计字符数的文本"}},"required":["text"]}
                """;
    }

    @Override
    public String execute(Map<String, Object> args) {
        if (args == null || args.isEmpty()){
            return "参数缺失：text（需要非空字符串）";
        }
        Object text = args.get("text");
        if (text == null || String.valueOf(text).isBlank()){
            return "参数缺失：text（需要非空字符串）";
        }
        return "字符数：" + String.valueOf(text).length();
    }
}
