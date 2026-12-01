package com.aimop.controller;

import com.aimop.common.result.Result;
import com.aimop.entity.ActivityTouchpoint;
import com.aimop.service.TouchpointService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * D4 验证接口 —— 供 Postman 调用
 *
 * <p>【怎么用】
 * <pre>
 * 1. Postman 请求头加 Authorization: Bearer &lt;登录拿到的 accessToken&gt;
 * 2. 调 /api/mq/touchpoint/delay 发一条延迟消息
 * 3. 在 IDEA Console 里看消费日志（过滤 couponCode 或 touchType）
 * 4. 在 DataGrip 里查 t_activity_touchpoint，对比 plan_time 和 send_time
 * </pre>
 *
 * <p>【验证的核心指标】
 * {@code TIMESTAMPDIFF(SECOND, plan_time, send_time)} ≈ 0
 * 说明消息【恰好在计划时刻】被投递 —— 延迟生效。
 */
@Slf4j
@RestController
@RequestMapping("/api/mq/touchpoint")
public class MqTouchpointController {

    @Resource
    private TouchpointService touchpointService;

    /**
     * 发送一条延迟触达消息
     *
     * <p>用法（Postman GET）：
     * {@code /api/mq/touchpoint/delay?activityId=1&userId=2&touchType=PREPARE&delaySeconds=10}
     *
     * @param activityId   活动ID
     * @param userId       用户ID
     * @param touchType    触达类型 PREPARE/START/END
     * @param delaySeconds 延迟秒数 —— 设 10 就是 10 秒后才投递
     * @return 触达记录ID + 计划触发时刻 + 下发时刻
     */
    @GetMapping("/delay")
    public Result<Map<String, Object>> sendDelay(
            @RequestParam Long activityId,
            @RequestParam Long userId,
            @RequestParam(defaultValue = "PREPARE") String touchType,
            @RequestParam(defaultValue = "10") long delaySeconds) {

        ActivityTouchpoint touchpoint = new ActivityTouchpoint();
        touchpoint.setActivityId(activityId);
        touchpoint.setUserId(userId);
        touchpoint.setTouchType(touchType);
        //  planTime / seq / status 全部由 Service 统一设置，Controller 不重复取时钟

        Long id = touchpointService.scheduleTouch(touchpoint, delaySeconds);
        LocalDateTime planTime = touchpoint.getPlanTime();   // Service 回填，用于回显

        Map<String, Object> data = new HashMap<>();
        data.put("touchpointId", id);
        data.put("下发时刻", planTime.minusSeconds(delaySeconds));
        data.put("计划触发时刻", planTime);
        data.put("延迟秒数", delaySeconds);
        if (id != null && id < 0) {
            data.put("提示", "延迟消息发送失败，记录已留存，等待兜底任务补发");
        } else {
            data.put("提示", "在 IDEA Console 观察消费时刻，在 DataGrip 对比 plan_time 与 send_time");
        }
        log.info("下发延迟触达消息 | touchpointId={} | delaySeconds={} | planTime={}", id, delaySeconds, touchpoint.getPlanTime());
        return Result.success(data);
    }

    /**
     * 顺序发送一批触达消息（同一 userId → 同一队列 → 严格 FIFO）
     *
     * <p>用法（Postman GET）：
     * {@code /api/mq/touchpoint/orderly?activityId=1&userId=2&touchType=START&count=5}
     *
     * <p>【要观察什么】
     * IDEA Console 里 5 条消息的 seq 必须是 1→2→3→4→5 严格递增。
     * 如果乱序，说明顺序消息没生效。
     */
    @GetMapping("/orderly")
    public Result<Map<String, Object>> sendOrderly(
            @RequestParam Long activityId,
            @RequestParam Long userId,
            @RequestParam(defaultValue = "START") String touchType,
            @RequestParam(defaultValue = "5") int count) {

        int sent = touchpointService.sendOrderlyBatch(activityId, userId, touchType, count);

        Map<String, Object> data = new HashMap<>();
        data.put("发送条数", sent);
        data.put("hashKey", String.valueOf(userId));
        data.put("提示", "在 IDEA Console 观察 seq 是否严格 1→" + count + " 递增");
        log.info("下发顺序触达消息 | activityId={} | userId={} | count={}", activityId, userId, count);
        return Result.success(data);
    }

    /**
     * 手动触发一次兜底补发（扫已到计划时刻但未触发的记录）
     */
    @GetMapping("/resend-overdue")
    public Result<Integer> resendOverdue() {
        int n = touchpointService.resendOverdue();
        return Result.success(n);
    }
}
