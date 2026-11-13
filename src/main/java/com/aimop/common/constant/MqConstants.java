package com.aimop.common.constant;

/**
 * MQ 相关常量
 *
 * <p>【为什么要集中管理】
 * Topic / Tag / ConsumerGroup 是【跨服务契约】——
 * 生产者和消费者必须用完全一样的字符串。
 * 散落在各处硬编码，改一个名字就找不到另一处，
 * 结果是消息永远消费不到，而且【不报错】。
 *
 * <p>【为什么用 final class 而不是 interface】
 * interface 的字段隐式 public static final，能用但：
 * ① 无法阻止实例化（interface 本身不能 new，但实现类可以）
 * ② 无法放私有构造器表达"这是常量类"的意图
 * ③ 常量类的语义用 final class + 私有构造器更明确
 */
public final class MqConstants {

    private MqConstants() {
        // 常量类，禁止实例化
    }

    /**
     * Topic：优惠券相关消息
     */
    public static final String TOPIC_COUPON = "coupon_topic";

    /**
     * Tag：领取成功
     */
    public static final String TAG_COUPON_RECEIVED = "received";

    /**
     * Tag：过期回收
     */
    public static final String TAG_COUPON_EXPIRED = "expired";

    /**
     * 消费组：通知
     */
    public static final String GROUP_COUPON_NOTIFY = "coupon_notify_group";

    /**
     * 消费组：过期回收
     */
    public static final String GROUP_COUPON_EXPIRE = "coupon_expire_group";
}
