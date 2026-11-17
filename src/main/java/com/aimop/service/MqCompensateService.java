package com.aimop.service;

/**
 * 消息补偿服务
 */
public interface MqCompensateService {

    /**
     * 扫描待重发的消息并重发
     *
     * @return 本次成功重发的条数
     */
    int resendPending();

    /**
     * 清理已完成的历史记录
     *
     * @param keepDays 保留天数
     * @return 清理条数
     */
    int cleanFinished(int keepDays);
}
