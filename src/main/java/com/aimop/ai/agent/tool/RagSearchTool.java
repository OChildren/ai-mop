package com.aimop.ai.agent.tool;

import com.aimop.ai.rag.ask.RagAskService;
import com.aimop.ai.rag.model.RagAskRequest;
import com.aimop.ai.rag.model.RagAskResponse;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class RagSearchTool implements AgentTool {

    private static final int TOP_K = 3;

    private final RagAskService ragAskService;

    public RagSearchTool(RagAskService ragAskService) {
        this.ragAskService = ragAskService;
    }

    @Override
    public String name() {
        return "rag_search";
    }

    @Override
    public String description() {
        return "查询项目知识库（接口文档、实施手册等），返回答案与引用来源。"
                + "用户询问系统接口用法、项目规范、技术方案等知识性问题时使用，不要凭记忆编造。";
    }

    @Override
    public String parametersSchema() {
        return """
                {"type":"object","properties":{
                  "question":{"type":"string","description":"要在知识库中检索的问题"}
                },"required":["question"]}
                """;
    }
    @Override
    public ToolResult executeWithUsage(Map<String, Object> args) {
        if (args == null) {
            return ToolResult.text("参数缺失：question");
        }
        Object questionObj = args.get("question");
        if (questionObj == null || questionObj.toString().isBlank()) {
            return ToolResult.text("参数缺失：question");
        }
        try {
            RagAskResponse resp = ragAskService.ask(new RagAskRequest(questionObj.toString(), TOP_K));
            String cited = resp.citedChunkIds().isEmpty()
                    ? "无引用"
                    : String.join("，", resp.citedChunkIds());
            return new ToolResult(resp.answer() + "\n引用：" + cited,
                    resp.promptTokens(), resp.completionTokens());
        } catch (Exception e) {
            return ToolResult.text("知识库查询失败：" + e.getMessage());
        }
    }

    @Override
    public String execute(Map<String, Object> args) {
        return executeWithUsage(args).text();
    }

}
