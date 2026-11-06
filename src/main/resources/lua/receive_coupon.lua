-- 秒杀抢券 Lua 脚本
--
-- 【作用】原子完成：查重 → 查库存 → 扣库存 → 记已领
-- 【为什么用 Lua】Redis 单线程执行脚本，执行期间不会被其他命令插入
--
-- KEYS[1] = 库存 key        coupon:stock:{activityId}
-- KEYS[2] = 已领集合 key    coupon:received:{activityId}
-- ARGV[1] = 用户ID
--
-- 返回：0=成功  1=库存不足  2=重复领取

-- ① 幂等检查：该用户是否已经领过
if redis.call('SISMEMBER', KEYS[2], ARGV[1]) == 1 then
    return 2
end

-- ② 库存检查
local stock = tonumber(redis.call('GET', KEYS[1]))
if stock == nil or stock <= 0 then
    return 1
end

-- ③ 扣减库存
redis.call('DECR', KEYS[1])

-- ④ 记录已领
redis.call('SADD', KEYS[2], ARGV[1])

-- ⑤ 返回成功
return 0
