package com.aimop.service.impl;

import com.aimop.entity.Activity;
import com.aimop.service.ActivityCacheService;
import jakarta.annotation.Resource;

import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
public class ActivityCacheServiceImpl implements ActivityCacheService {

    @Resource
    private RedisTemplate<String, Object> redisTemplate;

    @Value("${cache.activity.detail-ttl}")
    private Long detailTtl;

    @Value("${cache.activity.null-ttl}")
    private Long nullTtl;

    @Value("${cache.activity.null-cache-enabled}")
    private Boolean nullCacheEnabled;

    /**
     * ttl随机值开关
     * <p>
     * 关闭时ttl为相同时间 复现缓存雪崩
     * <p>
     * 开启时ttl为相同时间+随机值 为了避免缓存雪崩
     */
    @Value("${cache.activity.ttl-random-enabled}")
    private boolean ttlRandomEnable;


    // 首先定义一个缓存key的前缀
    private static final String KEY_PREFIX = "activity:detail:";

    /**
     * 定义一个空值
     * <p>
     * 以防有攻击者一直请求一个不存在的值搞垮数据库
     */
    private static final String NULL_MARK = "";

    /**
     * 空值标记使用 -1L 不再使用 Long.MAX_VALUE 理论上 MAX_VALUE 是有业务意义的
     */
    public static final Long NULL_MARK_SIMPLE = -1L;

    /**
     * 读缓存
     * <p>
     * 会有三种情况
     * <p>
     * 1.查询不到数据 返回null 让去查库
     * <p>
     * 2.查询到数据 是空值标记 要告诉调用方 活动不存在 请勿重复查询
     * <p>
     * 3.查询到数据 是活动信息 正常返回
     */
    @Override
    public Activity get(Long id) {
        //  先构建Key
        String fullKey = buildKey(id);
        //  查询缓存
        Object o = redisTemplate.opsForValue().get(fullKey);
        if (o == null) {
            //  没有查到
            return null;
        } else if (ObjectUtils.isEmpty(o)) {
            //  有值但是是空值标记
            Activity activity = new Activity();
            activity.setId(NULL_MARK_SIMPLE);
            return activity;
        } else if (o instanceof Activity) {
            //  有正常 Activity 值
            return (Activity) o;
        } else {
            //  脏数据
            log.warn("查询到活动信息脏数据 | traceId={} | key={} | value={}", MDC.get("traceId"), fullKey, o);
            return null;
        }
    }

    /**
     * 构建key key的设计思路 冒号分层+前缀固定+稳定不变的最后一个值
     */
    private String buildKey(Long id) {
        return KEY_PREFIX + id;
    }

    /**
     * 写入缓存
     * <p>
     * 两种情况
     * <p>
     * 1.正常Activity活动
     * <p>
     * 2.Activity==null 说明 活动不存在 存NULL_MARK
     *
     * @param activity 活动信息
     * @return
     */
    @Override
    public void set(Activity activity, Long id) {
        String key = buildKey(id);
        long detailTtlRandom = 0L;
        if (ttlRandomEnable) {
            //  开启ttl随机值 实际生产中偏移值为 tll + 0%~20%
            detailTtlRandom = ThreadLocalRandom.current().nextLong(0, detailTtl / 5);
        }
        if (activity == null) {
            //  经过db查询后 确认活动不存在 写入一个短ttl的k-v到缓存中
            redisTemplate.opsForValue().set(key, NULL_MARK, nullTtl, TimeUnit.SECONDS);
        } else {
            //  是正常的activity
            redisTemplate.opsForValue().set(key, activity, detailTtl + detailTtlRandom, TimeUnit.SECONDS);
        }
    }

    @Override
    public void delete(Long id) {
        String key = buildKey(id);
        redisTemplate.delete(key);
    }
}
