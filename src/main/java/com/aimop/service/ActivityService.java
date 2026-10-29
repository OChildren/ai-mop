package com.aimop.service;

import com.aimop.common.result.PageResult;
import com.aimop.dto.ActivityAuditDTO;
import com.aimop.dto.ActivityCreateDTO;
import com.aimop.dto.ActivityQueryDTO;
import com.aimop.entity.Activity;

import java.io.OutputStream;

/**
 * 活动相关接口
 */
public interface ActivityService {

    /**
     * 活动创建
     */
    Long create(ActivityCreateDTO dto);

    /**
     * 通过活动Id 查询活动
     */
    Activity getById(Long id);

    /**
     * 活动审批流转
     */
    void audit(Long id, ActivityAuditDTO dto);

    /**
     * 活动分页查询
     */
    PageResult<Activity> page(ActivityQueryDTO dto);

    /**
     * 活动数据导出
     */
    void export(ActivityQueryDTO dto, OutputStream outputStream);
}
