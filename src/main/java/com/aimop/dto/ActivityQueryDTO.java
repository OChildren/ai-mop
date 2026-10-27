package com.aimop.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ActivityQueryDTO {
    /**
     * 活动名称 模糊查询
     */
    private String activityName;
    /**
     * 活动状态
     */
    private Integer status;
    /**
     * 活动类型
     */
    private Integer activityType;
    /**
     * 活动创建人 Id
     */
    private Long creatorId;
    /**
     * 页码
     */
    @NotNull(message = "页码不能为空")
    private Integer pageNum = 1;
    /**
     * 每页展示数量
     */
    @NotNull(message = "页面大小不能为空")
    private Integer pageSize = 10;
}
