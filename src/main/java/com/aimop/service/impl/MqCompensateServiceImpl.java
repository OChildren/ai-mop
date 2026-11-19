package com.aimop.service.impl;

import com.aimop.entity.CouponMessageRecord;
import com.aimop.mapper.CouponMessageRecordMapper;
import com.aimop.mq.message.CouponReceivedMessage;
import com.aimop.mq.producer.CouponMessageProducer;
import com.aimop.service.MqCompensateService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Slf4j
@Service
public class MqCompensateServiceImpl implements MqCompensateService {

    /**
     * 最大重试次数 —— 超过则放弃
     */
    private static final int MAX_RETRY = 5;

    /**
     * 单次最多重发多少条 —— 防止一次拉太多把内存打满
     */
    private static final int BATCH_SIZE = 100;
    /**
     * 定义一个 时间格式
     */
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");


    @Resource
    private CouponMessageRecordMapper couponMessageRecordMapper;
    @Resource
    private CouponMessageProducer couponMessageProducer;


    @Override
    public int resendPending() {
        LambdaQueryWrapper<CouponMessageRecord> wrapper = new LambdaQueryWrapper<>();

        wrapper.eq(CouponMessageRecord::getStatus, 0)
                .and(w -> w.isNull(CouponMessageRecord::getNextRetryTime).or().le(CouponMessageRecord::getNextRetryTime, LocalDateTime.now()))
                .orderByAsc(CouponMessageRecord::getId);
        Page<CouponMessageRecord> page = new Page<>(1, BATCH_SIZE);
        Page<CouponMessageRecord> recordPage = couponMessageRecordMapper.selectPage(page, wrapper);
        List<CouponMessageRecord> records = recordPage.getRecords();
        int success = 0;
        /* 开始逐条重发 */
        for (CouponMessageRecord record : records) {
            CouponReceivedMessage msg = new CouponReceivedMessage();
            msg.setCouponId(record.getCouponId());
            msg.setCouponCode(record.getCouponCode());
            msg.setActivityId(record.getActivityId());
            msg.setUserId(record.getUserId());
            msg.setReceiveTime(record.getReceiveTime());
            boolean ok = couponMessageProducer.trySend(msg);
            //  兜底 null：retryCount 在 DB 是 NOT NULL DEFAULT 0，但不该依赖隐式约定
            Integer retryCountObj = record.getRetryCount();
            int retryCount = (retryCountObj == null) ? 0 : retryCountObj;
            if (ok) {
                record.setStatus(1);
                record.setRetryCount(retryCount + 1);
                couponMessageRecordMapper.updateById(record);
                success++;
            } else {
                if (retryCount + 1 >= MAX_RETRY) {
                    //  说明当前已经达到了最大重试次数,无需再重试
                    record.setStatus(2);
                    couponMessageRecordMapper.updateById(record);
                    log.error("发送程序已达最大重试次数,放弃继续重试 | traceId={} | id={} ", MDC.get("traceId"), record.getId());
                } else {
                    //  重发失败时 重发次数+1 修改下次重试时间
                    record.setRetryCount(retryCount + 1);
                    //  重试时间为指数递增 左移实现2^retryCount
                    record.setNextRetryTime(LocalDateTime.now().plusMinutes(1L << retryCount));
                    couponMessageRecordMapper.updateById(record);
                    String nextRetryTime = FORMATTER.format(record.getNextRetryTime());
                    log.warn("发送程序仍重试失败,计划进行下次重试 | traceId={} | id={} | nextRetryTime={} ", MDC.get("traceId"), record.getId(), nextRetryTime);
                }
            }
        }
        return success;
    }

    /**
     * 重试表 t_coupon_received_message 清理方法,清理status!=0 且 createTime+keepDays < now 的记录
     * @param keepDays 保留天数
     * @return 清理条数
     */
    @Override
    public int cleanFinished(int keepDays) {
        LocalDateTime minusDays = LocalDateTime.now().minusDays(keepDays);
        LambdaQueryWrapper<CouponMessageRecord> wrapper = new LambdaQueryWrapper<>();
        return couponMessageRecordMapper.delete(
                wrapper.ne(CouponMessageRecord::getStatus, 0)
                        .le(CouponMessageRecord::getCreateTime, minusDays)
        );
    }
}
