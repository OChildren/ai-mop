package com.aimop.ai.agent.tool;

import java.util.Map;

/**
 * 一个可被模型调用的工具。模型只读清单信息，不执行任何代码。
 */
public interface AgentTool {
    // 工具唯一名，模型靠它指定调谁
    String name();

    // 给模型看的「接口文档」，写不清就选错
    String description();

    // 参数说明（JSON Schema 字符串，先不做结构化对象）
    String parametersSchema();

    // 后端真正执行，返回文本结果
    String execute(Map<String, Object> args);

    /** 带消耗的执行：默认包一层 execute；内部调了模型的工具覆写它回传 token */
    default ToolResult executeWithUsage(Map<String, Object> args) {
        return ToolResult.text(execute(args));
    }
}
