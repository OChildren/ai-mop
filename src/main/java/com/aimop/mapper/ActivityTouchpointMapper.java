package com.aimop.mapper;

import com.aimop.entity.ActivityTouchpoint;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 营销触达 Mapper
 */
@Mapper
public interface ActivityTouchpointMapper extends BaseMapper<ActivityTouchpoint> {

    /**
     * ★ 只回填 msgId —— 禁止用 updateById 做这件事。
     *
     * <p>【为什么】
     * updateById 是 MyBatis-Plus 的【全字段更新】，SET 里会带上 status=0。
     * 发送成功后回填 msgId 的那一刻，消费线程可能正在把 status 改成 1；
     * 两个 UPDATE 并发，谁后提交谁赢。一旦 updateById 后提交，
     * status 被覆盖回 0 → 兜底任务扫到 → 重复补发。
     *
     * <p>只更新需要的那一列，就不会碰消费端的状态，竞态自然消失。
     */
    @Update("UPDATE t_activity_touchpoint SET msg_id = #{msgId} WHERE id = #{id}")
    int updateMsgId(@Param("id") Long id, @Param("msgId") String msgId);

    /**
     * ★ CAS 抢占消费权：status 0→1 并回填实际发送时刻。
     *
     * <p>【为什么用一条 UPDATE 而不是「先 SELECT 再 UPDATE」】
     * 先查再改存在检查-执行竞态：两个消费线程同时查到 status=0，
     * 都认为自己该发，就会重复触达。UPDATE ... WHERE status=0 由数据库
     * 行锁保证原子性，只有抢到的那个线程拿到 affectedRows=1。
     *
     * <p>【和 D3 的区别】
     * D3 用唯一索引 INSERT 做幂等；这里记录是发送前就落好的，
     * 不能靠 INSERT 判重，改用「状态 CAS」—— 同一个思想，两种载体。
     *
     * @param id       触达记录ID（消息体里带过来）
     * @param sendTime 实际发送时刻，由消费端传入，用于和 plan_time 对比
     * @return 1=首次消费成功；0=已触发/重复消息，调用方直接跳过
     */
    @Update("UPDATE t_activity_touchpoint " +
            "SET status = 1, send_time = #{sendTime} " +
            "WHERE id = #{id} AND status = 0")
    int markSent(@Param("id") Long id, @Param("sendTime") LocalDateTime sendTime);

    /**
     * 扫描已到计划时刻但仍未触发的记录（兜底补偿用）
     *
     * <p>【为什么必须带 status=0】
     * 不加这个条件会把已成功消费的记录也捞出来重复补发。
     *
     * @param limit 单轮上限，防止一次捞太多把定时任务拖死
     */
    @Select("SELECT * FROM t_activity_touchpoint " +
            "WHERE status = 0 AND plan_time <= NOW() " +
            "ORDER BY plan_time ASC LIMIT #{limit}")
    List<ActivityTouchpoint> selectOverdue(@Param("limit") int limit);
}
