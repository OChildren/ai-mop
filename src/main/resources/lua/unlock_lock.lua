-- 释放分布式锁的 Lua 脚本
--
-- 【为什么必须用 Lua】
-- 校验 value 和删除 key 如果分两步，中间锁可能过期、被别人拿走
--   GET lockKey → 是自己的
--   （此时锁过期了，线程B 拿到了新锁）
--   DEL lockKey → ★ 删掉了线程B 的锁
--
-- Redis 单线程执行脚本，执行期间不会被其他命令插入
-- 所以「校验 + 删除」对外表现为一个原子操作
--
-- KEYS[1] = 锁的 key
-- ARGV[1] = 我持有的 value
-- 返回 1=释放成功  0=不是我的锁，没删
if redis.call('GET', KEYS[1]) == ARGV[1] then
    return redis.call('DEL', KEYS[1])
else
    return 0
end
