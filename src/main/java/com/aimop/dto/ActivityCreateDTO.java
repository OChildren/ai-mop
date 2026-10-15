package com.aimop.dto;


import jakarta.validation.constraints.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 给活动加上一些业务校验
 */
@Data
public class ActivityCreateDTO {

    @NotBlank(message = "活动名称不能为空")
    @Size(max = 100, message = "活动名称不能超过100个字符")
    private String activityName;

    @NotNull(message = "活动类型不能为空")
    private Integer activityType;

    @NotNull(message = "每人限领数量不能为空")
    @Min(value = 1, message = "每人限领数量至少为1")
    @Max(value = 10, message = "每人限领数量最多10")
    private Integer perLimit;

    @Future(message = "活动开始时间必须是将来的时间")
    private LocalDateTime startTime;
}
