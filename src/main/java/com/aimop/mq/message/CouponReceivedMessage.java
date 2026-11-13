package com.aimop.mq.message;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 优惠券领取成功消息体
 */
@Data
public class CouponReceivedMessage implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 券记录ID
     */
    private Long couponId;

    /**
     * 活动ID
     */
    private Long activityId;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 券码
     */
    private String couponCode;

    /**
     * 领取时间（业务时间，不是 create_time）
     */
    private LocalDateTime receiveTime;

    /** 状态 0=待重发 1=已成功 2=已放弃 */
    private Integer status;

}
