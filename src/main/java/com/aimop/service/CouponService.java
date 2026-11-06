package com.aimop.service;

public interface CouponService {

    /**
     * 初始化活动库存库存
     * @param activityId    活动编码
     * @param totalStock    优惠券总数
     */
    void initStock(Long activityId, int totalStock);

    /**
     * 抢券接口
     * @param activityId    活动Id
     * @param userId    用户Id
     * @return  券码
     */
    String receiveCoupon(Long activityId, Long userId);
}
