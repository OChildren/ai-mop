package com.aimop.config;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.PropertyAccessor;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.jsontype.impl.LaissezFaireSubTypeValidator;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;

/**
 * Redis配置
 * <p>
 * 需要自定义序列化
 * 因为Spring默认使用 jdk 序列化 存入redis-cli后是二进制内容
 * <p>
 * 自定义序列化
 * <p>
 * key选择String序列化 写入什么看到就是什么
 * <p>
 * value选择JSON序列化 将实体原样存入Redis 反序列化时还能拿到实体类型
 */
@Configuration
public class RedisConfig {

    @Bean
    public RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory factory) {
        RedisTemplate<String, Object> redisTemplate = new RedisTemplate<>();
        redisTemplate.setConnectionFactory(factory);

        //  key使用String序列化
        StringRedisSerializer stringRedisSerializer = new StringRedisSerializer();
        redisTemplate.setKeySerializer(stringRedisSerializer);
        redisTemplate.setHashKeySerializer(stringRedisSerializer);

        //  value使用JSON序列化
        ObjectMapper om = new ObjectMapper();
        //  支持LocalDateTime
        om.registerModule(new JavaTimeModule());
        //  时间存字符串 不是数组
        om.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        om.setVisibility(PropertyAccessor.ALL, JsonAutoDetect.Visibility.ANY);
        // 开启类型信息 —— 不开的话反序列化出来是 LinkedHashMap，
        // 调用 activity.getActivityName() 会 ClassCastException
        om.activateDefaultTyping(LaissezFaireSubTypeValidator.instance, ObjectMapper.DefaultTyping.NON_FINAL);
        redisTemplate.setValueSerializer(new GenericJackson2JsonRedisSerializer(om));
        redisTemplate.setHashValueSerializer(new GenericJackson2JsonRedisSerializer(om));
        redisTemplate.afterPropertiesSet();
        return redisTemplate;

    }
}
