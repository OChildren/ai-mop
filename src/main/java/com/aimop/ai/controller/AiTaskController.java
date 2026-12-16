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
                "## 一、登录与身份认证\n" +
                "登录页负责校验用户身份，前端收集账号与口令后提交到 POST /api/v1/auth/login。服务端先做表单必填与长度校验，再由认证服务查询用户表中的密码摘要，比对通过后才签发访问令牌。访问令牌采用 JWT 格式，包含用户编号、昵称与令牌类型，前端将其保存在 localStorage，并在后续请求的 Authorization 头中携带。令牌有效期内无需重复登录，临近过期时由刷新接口换取新令牌，刷新令牌不允许直接访问业务接口。用户登出时把令牌唯一标识写入 Redis 黑名单，让已签发的令牌立即失效。连续五次输错口令会触发图形验证码，验证码由网关统一校验，避免认证服务被暴力尝试拖垮。审计日志记录每次登录的来源地址、设备指纹、耗时与结果，便于事后追溯异常登录行为。密码重置走独立的邮件验证流程，重置链接十分钟过期且不复用登录接口。多端登录策略由配置开关控制，开启后同一账号只允许保留最近一个有效令牌。\n" +
                "\n" +
                "## 二、优惠券秒杀与库存扣减\n" +
                "秒杀页是并发压力最集中的页面，用户在倒计时结束后点击领取，请求打到 POST /coupons/{id}/grab。库存不能直接在数据库里做行级扣减，否则高并发下会出现超卖；实现上先用 Lua 脚本在 Redis 中原子预扣，预扣成功后发送事务消息到 RocketMQ，由消费端异步落库生成领取记录。消息消费失败按退避策略重试，超过重试上限进入死信队列由人工补偿。前端在倒计时期间轮询活动状态，领取结果通过动画与弹窗反馈，重复点击由按钮禁用与用户维度的幂等键共同拦截。活动结束后对账任务比对 Redis 预扣数量与数据库领取记录，差额会生成告警工单。预热阶段把活动配置与库存快照加载进本地缓存，避免开抢瞬间集中回源压垮数据库。风控侧对同一设备短时间内的高频领取做限流，命中规则后直接返回活动太热门的提示。\n" +
                "\n" +
                "## 三、知识库文档上传与切片\n" +
                "知识库管理页支持拖拽上传文档，上传请求走 POST /knowledge/upload，服务端先校验文件类型与大小，再把原始文件写入对象存储并记录版本号。上传完成后触发异步解析任务，把文档正文按段落边界与句子边界切成若干文本块，每块附带文档编号、来源文件名与顺序号。切片结果在页面上提供预览，运营人员可以手工合并过短的块或拆分过长的块，确认后再进入向量化流程。向量化服务把每个文本块转换成定长浮点数数组，连同块编号一起写入向量库，供后续的相似度检索使用。同一文档的多次上传会生成新版本，旧版本向量在切换完成后延迟清理，保证检索期间不出现空窗。解析失败的文件会保留原始文件并标记失败原因，支持在页面上重新发起解析。权限方面只有知识库管理员可以上传文档与重建索引，普通用户只能检索内容与查看引用来源。\n" +
                "\n" +
                "## 四、数据看板与图表渲染\n" +
                "数据看板页用 ECharts 渲染折线图、饼图、漏斗图与榜单四类图表，数据来自 GET /dashboard/overview 接口返回的聚合结果。折线图展示近三十天的活跃趋势，饼图按业务线拆分占比，漏斗图刻画从曝光到下单的转化，榜单按销售额排序展示前十名。页面首次加载时并发请求四个图表的数据，各自独立展示加载态与错误态，单个图表失败不影响其他图表。时间范围切换会带上起止日期重新拉取，查询结果在浏览器本地按维度缓存五分钟，避免用户反复切换时的重复请求。图表配色跟随系统主题，深色模式下需要单独调整坐标轴与标签的对比度。导出功能把当前筛选条件与图表数据组装成表格文件，导出任务超过阈值时转为后台异步生成并通知用户下载。埋点会记录每个图表的曝光与交互，用于后续优化看板布局。\n" +
                "\n" +
                "## 五、消息通知与链路追踪\n" +
                "系统在业务事件发生后通过 RocketMQ 发送通知消息，消费端按事件类型分发到短信、站内信与邮件三个渠道，投递失败会记录原因并按阶梯间隔重试。为避免重复投递，消费端以业务单号加渠道作为幂等键，命中已处理记录时直接确认消费成功。全链路排障依赖 traceId，请求进入时由过滤器生成并写入 MDC，跨服务调用通过请求头透传，日志框架把它打印在每行日志的固定位置。异常统一由全局异常处理器包装成标准响应体，业务异常只返回错误码与通用文案，不向调用方暴露堆栈与内部细节。定时任务的状态、耗时与处理条数会写入监控表，超过阈值触发企业微信告警。灰度发布期间通过配置开关控制新旧逻辑的流量比例，开关变更留痕并记录操作人。压测环境与生产环境使用独立的命名空间，防止消息队列主题与缓存键互相污染。\n" +
                "\n" +
                "---\n");
        System.out.println(ingest);
        System.out.println(vectorStore.size());
        return Result.success();
    }


}
