package com.aimop.controller;

import com.aimop.common.result.PageResult;
import com.aimop.common.result.Result;
import com.aimop.dto.ActivityAuditDTO;
import com.aimop.dto.ActivityCreateDTO;
import com.aimop.dto.ActivityQueryDTO;
import com.aimop.entity.Activity;
import com.aimop.service.ActivityService;
import com.aimop.util.UserContext;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@RestController
@RequestMapping("/api/activities")
public class ActivityController {

    @Resource
    ActivityService activityService;

    /**
     * 活动创建
     */
    @PostMapping
    public Result<Long> createActivity(@Valid @RequestBody ActivityCreateDTO dto) {
        return Result.success(activityService.create(dto));
    }

    /**
     * 活动详情查询 通过 Id
     */
    @GetMapping("/{id}")
    public Result<Activity> selectActivityById(@PathVariable Long id) {
        return Result.success(activityService.getById(id));
    }

    /**
     * 审批流转
     */
    @PostMapping("/{id}/audit")
    public Result<String> activityAudit(@PathVariable Long id, @RequestBody @Valid ActivityAuditDTO dto) {
        dto.setAuditorId(UserContext.getUserId());
        activityService.audit(id, dto);
        return Result.success("操作成功");
    }

    /**
     * 分页查询活动
     */
    @GetMapping
    public Result<PageResult<Activity>> selectActivityByPage(@Valid ActivityQueryDTO dto) {
        return Result.success(activityService.page(dto));
    }

    /**
     * 活动列表导出接口
     */
    @PostMapping("/export")
    public void export(@Valid @RequestBody ActivityQueryDTO dto, HttpServletResponse response) throws IOException {
        // 文件名带时间戳
        String fileName = "活动列表_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".xlsx";

        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());

        //  设置 中文文件名的编码
        String encoded = URLEncoder.encode(fileName, StandardCharsets.UTF_8);
        response.setHeader("Content-Disposition",
                "attachment; filename*=UTF-8''" + encoded);

        activityService.export(dto, response.getOutputStream());

    }
}
