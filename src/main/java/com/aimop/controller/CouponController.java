package com.aimop.controller;


import com.aimop.common.result.Result;
import com.aimop.service.CouponService;
import com.aimop.util.UserContext;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 抢券Controller
 */
@RestController
@RequestMapping("/api/coupons")
public class CouponController {

    @Resource
    private CouponService couponService;


    @PostMapping("/{activityId}/receive")
    public Result<String> receive(@PathVariable Long activityId){
        Long userId = UserContext.getUserId();
        String couponId = couponService.receiveCoupon(activityId, userId);
        return Result.success(couponId);
    }
}
