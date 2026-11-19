package com.aimop.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_coupon_notify_log")
public class CouponNotifyLog {

    @TableId(value="id", type= IdType.AUTO)
    private Long id;

    private Long couponId;

    private Long userId;

    private String couponCode;

    private String msgId;

    /**
     * 通知状态
     */
    private Integer notifyStatus;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

}
