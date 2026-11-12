package com.aimop.util;

import jakarta.annotation.Resource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Component
public class RedisLockUtil {


    @Resource
    StringRedisTemplate stringRedisTemplate;

    private static final ThreadLocal<String> LOCAL_VALUE = new ThreadLocal<>();

    /**
     * 释放锁的lua脚本
     */
    private static final RedisScript<Long> UNLOCK_SCRIPT = RedisScript.of(new ClassPathResource("lua/unlock_lock.lua"));


    /**
     * 获取锁的方法
     *
     * @param lockKey   锁的key
     * @param waitTime  等待时间(拿不到锁时等待多长时间)
     * @param leaseTime 持有时间(拿到锁后 持有多长时间)
     * @param unit      时间单位
     * @return
     */
    public boolean tryLock(String lockKey, long waitTime, long leaseTime, TimeUnit unit) throws InterruptedException {

        String value = UUID.randomUUID().toString();
        //  目标超时时间
        long targetMillis = unit.toMillis(waitTime) + System.currentTimeMillis();
        while (!(Boolean.TRUE.equals(stringRedisTemplate.opsForValue().setIfAbsent(lockKey, value, leaseTime, unit)))) {
            //  没拿到锁 需要等待
            if (targetMillis < System.currentTimeMillis()) {
                //  说明等待超时了
                return false;
            }
            Thread.sleep(10);
        }
        //  抢到锁了要把value放到threadLocal中
        LOCAL_VALUE.set(value);
        //  拿到了锁
        return true;
    }

    /**
     * @param lockKey 锁的key
     */
    public boolean unlock(String lockKey) {

        String localValue = LOCAL_VALUE.get();
        if (localValue == null) {
            //  未加锁
            return false;
        }
        Long execute = 0L;
        try {
            execute = stringRedisTemplate.execute(UNLOCK_SCRIPT, Collections.singletonList(lockKey), localValue);
            if (execute != 1){
                return false;
            }
            return true;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }finally {
            LOCAL_VALUE.remove();
        }
    }
}
