package com.aimop.controller;


import com.aimop.common.exception.BizException;
import com.aimop.common.result.PageResult;
import com.aimop.common.result.Result;
import com.aimop.common.result.ResultCode;
import com.aimop.dto.ActivityCreateDTO;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/test")
public class TestResultController {

    @GetMapping("/success")
    public Result<String> success() {
        log.info("测试日志输出内容");
        return Result.success("业务数据内容");
    }

    @GetMapping("/fail")
    public Result<String> fail() {
        return Result.fail(ResultCode.COUPON_SOLD_OUT);
    }

    @GetMapping("/systemFail")
    public Result<String> systemFail() {
        return Result.fail(new RuntimeException("服务器异常").getLocalizedMessage());
    }

    @GetMapping("/page")
    public Result<PageResult<String>> page(){
        List<String> listResult = List.of("A", "B", "C");
        return Result.success(new PageResult<>(listResult,101,2,20));
    }

    /**
     * 测试业务异常
     */
    @GetMapping("/throwBiz")
    public Result<String> throwBiz() {
        throw new BizException(ResultCode.COUPON_SOLD_OUT);
    }

    /**
     * 测试业务字段异常
     * 效果:
     * Get请求时:
     * 15:48:10.989 [http-nio-8080-exec-2] [bb116b03d6aa4427ad0feef8a64f3b4f] WARN  c.a.c.e.GlobalExceptionHandler - 请求方式不支持 | traceId=bb116b03d6aa4427ad0feef8a64f3b4f | method = GET
     * {
     *     "code": 20001,
     *     "message": "不支持 GET 请求，请使用 POST",
     *     "data": null,
     *     "traceId": "bb116b03d6aa4427ad0feef8a64f3b4f",
     *     "timestamp": 1792050490991
     * }
     *
     * 改为Post 但无参数时:
     * 11:05:19.431 [http-nio-8080-exec-5] [a0083a576b60441e8e9865fede7942e2] WARN  c.a.c.e.GlobalExceptionHandler - 请求体格式异常 | traceId=a0083a576b60441e8e9865fede7942e2
     * {
     *     "code": 20001,
     *     "message": "请求体格式错误, 请检查 JSON 格式",
     *     "data": null,
     *     "traceId": "a0083a576b60441e8e9865fede7942e2",
     *     "timestamp": 1792033519433
     * }
     *
     * 有了JSON格式的入参后但参数不传时:
     * 11:06:10.478 [http-nio-8080-exec-3] [92be280ec80049b18091d5c67d50d571] WARN  c.a.c.e.GlobalExceptionHandler - 参数校验失败 | traceId=92be280ec80049b18091d5c67d50d571 | msg=活动类型不能为空; 每人限领数量不能为空; 活动名称不能为空
     * {
     *     "code": 20001,
     *     "message": "活动类型不能为空; 每人限领数量不能为空; 活动名称不能为空",
     *     "data": null,
     *     "traceId": "92be280ec80049b18091d5c67d50d571",
     *     "timestamp": 1792033570479
     * }
     */
    @PostMapping("/validate")
    public Result<String> validate(@Valid @RequestBody ActivityCreateDTO dto) {
        return Result.success("校验通过");
    }

    /**
     * 测试NEP情况,应该由异常兜底进行返回
     * 堆栈打印:
     * 11:20:28.608 [http-nio-8080-exec-5] [54c1656aab274254b40b7eb92bb25ada] ERROR c.a.c.e.GlobalExceptionHandler - 系统异常 | traceId=54c1656aab274254b40b7eb92bb25ada | uri=/api/test/nepTest | message=Cannot invoke "com.aimop.dto.ActivityCreateDTO.getActivityName()" because "activityCreateDTO" is null
     * java.lang.NullPointerException: Cannot invoke "com.aimop.dto.ActivityCreateDTO.getActivityName()" because "activityCreateDTO" is null
     * 	at com.aimop.controller.TestResultController.nepTest(TestResultController.java:94)......
     * 	实际响应:
     * 	    {
     *   "code": 50000,
     *   "message": "系统繁忙，请联系管理员",
     *   "data": null,
     *   "traceId": "54c1656aab274254b40b7eb92bb25ada",
     *   "timestamp": 1792034428610
     * }
     */
    @GetMapping("/nepTest")
    public Result<String> nepTest() {
        ActivityCreateDTO activityCreateDTO = null;
        activityCreateDTO.getActivityName();
        return Result.success("操作成功");
    }

    /**
     * 测试缺少必要请求参数情形
     * 请求url:http://localhost:8080/api/test/missingParamExceptionTest
     * 日志打印:14:24:26.435 [http-nio-8080-exec-1] [099353012ae5454f8ea04e20e4389717] WARN  c.a.c.e.GlobalExceptionHandler - 缺少请求参数 | traceId=099353012ae5454f8ea04e20e4389717 | param=userId
     * 响应:
     * {
     *     "code": 20001,
     *     "message": "缺少必要参数: userId",
     *     "data": null,
     *     "traceId": "099353012ae5454f8ea04e20e4389717",
     *     "timestamp": 1792045466438
     * }
     *
     * 成功情况:http://localhost:8080/api/test/missingParamExceptionTest?userId=2234
     * {
     *     "code": 0,
     *     "message": "操作成功",
     *     "data": "操作成功: 2234",
     *     "traceId": "3468d77d60854553a056715f4e4d2601",
     *     "timestamp": 1792045546002
     * }
     */
    @GetMapping("/missingParamExceptionTest")
    public Result<String> missingParamExceptionTest(@RequestParam String userId){
        return Result.success("操作成功: " + userId);
    }


}
