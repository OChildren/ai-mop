package com.aimop.ai.controller;

import com.aimop.ai.model.AiTaskVO;
import com.aimop.ai.model.SubmitRequest;
import com.aimop.ai.rag.DocumentChunk;
import com.aimop.ai.rag.DocumentDto;
import com.aimop.ai.rag.ingest.DocumentIngestService;
import com.aimop.ai.rag.splitter.ChunkSplitter;
import com.aimop.ai.rag.store.VectorStore;
import com.aimop.common.result.Result;
import com.aimop.entity.AiGeneration;
import com.aimop.enums.AiTaskStatus;
import com.aimop.service.AiGenerationService;
import com.aimop.util.UserContext;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/ai/task")
public class AiTaskController {

    @Resource
    private AiGenerationService aiGenerationService;
    @Resource
    private ChunkSplitter chunkSplitter;
    @Resource
    private VectorStore vectorStore;
    @Resource
    private DocumentIngestService documentIngestService;

    @PostMapping
    public Result<String> submit(@Valid @RequestBody SubmitRequest submitRequest) {
        Long userId = UserContext.getUserId();
        String taskNo = aiGenerationService.submit(userId, submitRequest.bizType(), submitRequest.promptText());
        return Result.success(taskNo);
    }

    @GetMapping("/{taskNo}")
    public Result<AiTaskVO> query(@PathVariable String taskNo) {
        Long userId = UserContext.getUserId();
        AiGeneration aiGenerationResult = aiGenerationService.query(taskNo, userId);
        AiTaskStatus aiTaskStatus = AiTaskStatus.of(aiGenerationResult.getStatus());
        return Result.success(
                new AiTaskVO(
                        aiGenerationResult.getTaskNo(),
                        aiGenerationResult.getStatus(),
                        aiTaskStatus.getMessage(),
                        aiGenerationResult.getContent(),
                        aiGenerationResult.getErrorMsg(),
                        aiGenerationResult.getDurationMs()
                )
        );
    }

    @PostMapping("/split")
    public Result<List<DocumentChunk>> split(@RequestBody DocumentDto dto) {
        return Result.success(chunkSplitter.split(dto.getDocId(), dto.getSource(), dto.getText()));
    }

    @GetMapping("/test")
    public Result<String> test() {
        int ingest = documentIngestService.ingest("1", "项目实施手册.md", "\n" +
                "## 五、前端页面清单\n" +
                "\n" +
                "> 全部交给 AI 生成，按序号顺序做。每个页面给 AI 的 prompt 里包含「组件名 + 交互要求 + 接口列表」。\n" +
                "\n" +
                "| 顺序 | 页面           | 核心交互                      | 技术要点              | 对应接口                        |\n" +
                "| -- | ------------ | ------------------------- | ----------------- | --------------------------- |\n" +
                "| 1  | 登录页          | 账号密码 → JWT 存 localStorage | 表单校验、token 刷新     | POST /api/v1/auth/login     |\n" +
                "| 2  | 布局框架         | 侧边栏 + 顶部用户信息 + 面包屑        | 路由守卫（无 token 跳登录） | GET /api/v1/auth/info       |\n" +
                "| 3  | 活动列表页        | 分页 + 多条件筛选 + 状态标签 + 导出    | 表格封装、字典枚举         | GET /api/v1/activities      |\n" +
                "| 4  | 活动编辑页        | 表单 + 审批流提交 + 版本历史抽屉       | 表单校验、状态机展示        | POST/PUT /activities        |\n" +
                "| 5  | 活动审批页        | 待办列表 + 审批弹窗 + 流转记录时间线     | 权限控制展示            | POST /activities/{id}/audit |\n" +
                "| 6  | **优惠券秒杀页**   | 倒计时 + 库存实时扣减 + 领取结果动画     | **并发点最集中**        | POST /coupons/{id}/grab     |\n" +
                "| 7  | **AI 文案工作台** | 参数面板 + SSE 流式输出 + 版本对比    | **技术含量最高**        | GET /ai/copywriting/stream  |\n" +
                "| 8  | 知识库管理        | 文件上传（拖拽）+ 切片预览 + 检索测试     | 上传进度、解析状态轮询       | POST /knowledge/upload      |\n" +
                "| 9  | **智能体编排页**   | 工具勾选 + 输入框 + 执行过程时间线      | **每步输入输出可展开**     | POST /agent/execute         |\n" +
                "| 10 | 数据看板         | ECharts 折线/饼图/漏斗/榜单       | 图表联动、定时刷新         | GET /dashboard/overview     |\n" +
                "| 11 | 用户权限页        | 用户列表 + 角色分配 + 菜单配置        | 树形选择              | GET/PUT /users              |\n" +
                "\n" +
                "---\n");
        System.out.println(ingest);
        System.out.println(vectorStore.size());
        return Result.success();
    }


}
