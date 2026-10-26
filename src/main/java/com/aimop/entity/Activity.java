package com.aimop.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 活动实体类
 */
@Data
@TableName("t_activity")
public class Activity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 活动编码
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    /**
     * 活动名称
     */
    private String activityName;
    /**
     * 活动类型
     */
    private Integer activityType;
    /**
     * 活动状态
     */
    private Integer status;
    /**
     * 活动开始时间
     */
    private LocalDateTime startTime;
    /**
     * 活动结束时间
     */
    private LocalDateTime endTime;
    /**
     * 总库存
     */
    private Integer totalStock;
    /**
     * 每人限领数量
     */
    private Integer perLimit;
    /**
     * 创建人Id
     */
    private Long creatorId;
    /**
     * 审批意见
     */
    private String auditOpinion;
    /**
     * 逻辑删除 1=已删除 0=正常
     */
    @TableLogic
    @JsonIgnore
    private Integer deleted;
    /**
     * 数据创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
    /**
     * 数据更新时间
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;





}
