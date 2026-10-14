package com.aimop.controller;


import com.aimop.common.result.PageResult;
import com.aimop.common.result.Result;
import com.aimop.common.result.ResultCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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
}
