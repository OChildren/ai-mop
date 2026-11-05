package com.aimop.util;

import com.aimop.entity.Activity;
import com.aimop.enums.ActivityStatus;
import com.aimop.mapper.ActivityMapper;
import com.aimop.service.ActivityCacheService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CacheProblemTest {

    private static final String NOT_EXIST_ID = "99999";

    @LocalServerPort
    private int port;

    @Resource
    private TestRestTemplate restTemplate;

    @Resource
    private RedisTemplate<String, Object> redisTemplate;

    @Resource
    private JdbcTemplate jdbcTemplate;

    @Resource
    private ActivityCacheService activityCacheService;

    @Resource
    private ActivityMapper activityMapper;

    private String token;

    /**
     * 登录拿 token
     *
     * <p>【⚠️ 顺序很重要】
     * 登录本身会查一次 DB（selectOne 查 t_user），
     * 所以计数器基准值必须在【登录之后】取，否则会把这次也算进去。
     */
    @BeforeEach
    void login() {
        Map<String, Object> resp = restTemplate.postForObject(
                "/api/auth/login",
                Map.of("username", "admin", "password", "123456"),
                Map.class);

        @SuppressWarnings("unchecked")
        Map<String, Object> data = (Map<String, Object>) resp.get("data");
        token = (String) data.get("accessToken");
        System.out.println("登录成功，token 长度: " + (token == null ? 0 : token.length()));
    }

    /**
     * 带 token 发 GET 请求
     */
    private String getWithToken(String path) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return restTemplate.exchange(path, HttpMethod.GET,
                new HttpEntity<>(headers), String.class).getBody();
    }

    /**
     * 读 MySQL 的 Com_select 计数器（只统计 SELECT 语句）
     *
     * <p>【为什么不用 Questions】
     * Questions 统计所有语句，包括连接握手的 SET/PING 等连接级命令，
     * 而且是全局的 —— DataGrip 等客户端的任何查询都会让它涨。
     * Com_select 只统计 SELECT，噪声小得多。
     *
     * <p>【⚠️ 使用前提】测试期间要断开 DataGrip 的数据库连接，
     * 否则它的查询也会计入这个计数器。
     */
    private long comSelect() {
        Map<String, Object> result = jdbcTemplate.queryForMap("SHOW GLOBAL STATUS LIKE 'Com_select'");
        // 列名就叫 "Value"，而且是字符串，要转 long
        return Long.parseLong(String.valueOf(result.get("Value")));
    }

    /**
     * 统计日志里 MyBatis 执行的 SELECT 次数（交叉验证用）
     */
    private long logSelectCount() {
        // ↓↓↓ TODO：读日志文件数 "ActivityMapper.selectById" 的行数 ↓↓↓
        return 0L;
    }

    // ============================================================
    // 复现 1：缓存穿透
    // ============================================================
    @Test
    @DisplayName("缓存穿透：查不存在的ID，DB被打了多少次")
    void testCachePenetration() {
        // ① 清理缓存
        redisTemplate.delete("activity:detail:" + NOT_EXIST_ID);

        // ② 记录基准值（登录已经完成，不会把登录那次算进来）
        long before = comSelect();

        // ③ 连续请求 1000 次不存在的 ID
        for (int i = 0; i < 1000; i++) {
            getWithToken("/api/activities/" + NOT_EXIST_ID);
        }

        // ④ 记录结束值
        long sqlCount = comSelect() - before;

        System.out.println("=== 穿透测试：DB 执行了 " + sqlCount + " 条 SELECT ===");

        // ⑤ 断言
        assertTrue(sqlCount <= 2,
                "有空值缓存时，DB 应该只被打 1 次左右，实际 " + sqlCount);
    }

    // ============================================================
    // 复现 2：缓存击穿
    // ============================================================
    @Test
    @DisplayName("缓存击穿：热点key过期瞬间的并发压力")
    void testCacheBreakdown() throws InterruptedException {
        // ① 预热：查一次存在的活动，把缓存写进去
        getWithToken("/api/activities/2");
        // 确认缓存里有
        System.out.println("缓存状态: " + redisTemplate.hasKey("activity:detail:2"));

        // ② 模拟"刚好过期"：直接删掉 key
        redisTemplate.delete("activity:detail:2");

        System.out.println("缓存状态: " + redisTemplate.hasKey("activity:detail:2"));


        // ③ 记录基准
        long before = comSelect();

        // ④ 100 个并发同时请求
        ConcurrentTestUtil.concurrentRun(100, () -> {
            getWithToken("/api/activities/2");
            return null;
        }, 30);

        // ⑤ 记录结束
        long sqlCount = comSelect() - before;
        System.out.println("=== 击穿测试：DB 执行了 " + sqlCount + " 条 SELECT ===");
    }

    /**
     * 批量插入测试活动
     */
    private void prepareActivities(int count) {
        activityMapper.delete(new LambdaQueryWrapper<Activity>().likeRight(Activity::getActivityName, "雪崩测试活动"));

        List<Activity> list = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Activity a = new Activity();
            a.setActivityName("雪崩测试活动" + i);
            a.setActivityType(1);
            a.setStatus(ActivityStatus.DRAFT.getCode());
            a.setCreatorId(1L);
            a.setPerLimit(1);
            a.setTotalStock(100);
            a.setStartTime(LocalDateTime.now().plusDays(1));
            a.setEndTime(LocalDateTime.now().plusDays(2));
            list.add(a);
        }
        activityMapper.insert(list);
    }

    @Test
    @DisplayName("缓存雪崩：大量key同时过期时的峰值压力")
    void testCacheAvalanche() throws Exception {
        //  新建1000个活动吧
        int activityNums = 1000;
        prepareActivities(activityNums);

        //  将这1000个活动写入缓存
        //  获取这100个活动的活动Id
        ArrayList<Long> ids = new ArrayList<>();
        for (int i = 0; i < activityNums; i++) {
            LambdaQueryWrapper<Activity> eq = new LambdaQueryWrapper<Activity>().eq(Activity::getActivityName, "雪崩测试活动" + i);
            Activity activity = activityMapper.selectOne(eq);
            ids.add(activity.getId());
        }
        //  ids获取完毕
        // 预热：把这 1000 个 id 的缓存都写进去
        // ★ 不走 HTTP，直接写 Redis —— 1000 个 key 1 秒内完成
        for (int i = 0; i < activityNums; i++) {
            Activity a = new Activity();
            a.setId(ids.get(i));
            a.setActivityName("雪崩测试活动" + i);
            a.setActivityType(1);
            a.setStatus(ActivityStatus.DRAFT.getCode());
            a.setCreatorId(1L);
            a.setPerLimit(1);
            a.setTotalStock(100);
            a.setStartTime(LocalDateTime.now().plusDays(1));
            a.setEndTime(LocalDateTime.now().plusDays(2));
            // TTL 统一 10 秒 —— 预热瞬间完成，所以不会有 key 在预热期间过期
//            redisTemplate.opsForValue().set("activity:detail:" + ids.get(i), a, 10, TimeUnit.SECONDS);
            //  开启随机ttl使用 set
            activityCacheService.set(a, ids.get(i));

        }
        //  预热完毕
        System.out.println("预热完成，缓存中 key 数量: " + redisTemplate.keys("activity:detail:*").size());
        //  测试时将缓存的ttl缩短一下 10s 批量过期,我们持续查询30s 覆盖20s这个过期时间
        long maxQps = 0L;
        AtomicInteger index = new AtomicInteger(0);
        for (int i = 0; i < 30; i++) {
            long before = comSelect();
            //  并发请求
            ConcurrentTestUtil.concurrentRun(33, () -> {
                int ii = index.getAndIncrement() % ids.size();
                getWithToken("/api/activities/" + ids.get(ii));
                return null;
            }, 90);
            long cost = comSelect() - before;
            maxQps = Math.max(maxQps, cost);
            System.out.println("第 " + i + " 秒: DB 被打 " + cost + " 次");
            Thread.sleep(1000);
        }

    }

}
