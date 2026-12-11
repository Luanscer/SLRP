package com.slrp.venue.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.slrp.venue.entity.Session;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * 场次 Mapper —— 防超卖的核心。
 */
@Mapper
public interface SessionMapper extends BaseMapper<Session> {

    /**
     * <b>原子扣减名额（本平台防超卖的唯一手段）。</b>
     *
     * <p>把「判断够不够」和「扣减」压进同一条 SQL 的一个原子操作里，
     * 由 InnoDB 的行锁保证并发安全：</p>
     *
     * <pre>
     * UPDATE t_session
     *    SET remaining_seats = remaining_seats - #{count}
     *  WHERE id = #{sessionId} AND remaining_seats &gt;= #{count}
     * </pre>
     *
     * <p>返回值语义：</p>
     * <ul>
     *   <li>{@code 1} —— 扣减成功</li>
     *   <li>{@code 0} —— 名额不足（或场次不存在/已删除），调用方应回滚整个下单事务</li>
     * </ul>
     *
     * <p><b>为什么不能「先查后改」</b>：若先 {@code SELECT remaining_seats} 得到 3，
     * 再判断 3 &gt;= 2 通过，然后 {@code UPDATE ... SET remaining_seats = 1}，
     * 两个并发事务会各自读到 3 并都认为够卖，最终卖出 4 份而库存只有 3 份。
     * 条件更新把判断放到了数据库行锁的保护范围内，从根本上消除这个竞态窗口。</p>
     *
     * @param sessionId 场次 ID
     * @param count     需要扣减的名额数
     * @return 受影响行数，1 成功 / 0 名额不足
     */
    @Update("UPDATE t_session "
            + "SET status = CASE WHEN remaining_seats - #{count} <= 0 THEN 2 ELSE status END, "
            + "    remaining_seats = remaining_seats - #{count}, "
            + "    booked_seats = booked_seats + #{count} "
            + "WHERE id = #{sessionId} AND remaining_seats >= #{count} AND deleted = 0")
    int deductSeats(@Param("sessionId") Long sessionId, @Param("count") Integer count);

    /**
     * 归还名额（订单取消 / 超时 / 退款时调用）。
     * <p>归还同样用增量表达式，避免覆盖式写回造成丢失更新。
     * 归还后若场次原本是「已满(2)」需重新置为「开放(1)」。</p>
     */
    @Update("UPDATE t_session "
            + "SET remaining_seats = remaining_seats + #{count}, "
            + "    booked_seats = CASE WHEN booked_seats >= #{count} THEN booked_seats - #{count} ELSE 0 END, "
            + "    status = CASE WHEN status = 2 THEN 1 ELSE status END "
            + "WHERE id = #{sessionId} AND deleted = 0 "
            + "  AND remaining_seats + #{count} <= total_seats")
    int restoreSeats(@Param("sessionId") Long sessionId, @Param("count") Integer count);

    /**
     * 核销后累加已核销名额与门店/项目统计。
     */
    @Update("UPDATE t_session SET verified_seats = verified_seats + #{count} "
            + "WHERE id = #{sessionId} AND deleted = 0")
    int increaseVerifiedSeats(@Param("sessionId") Long sessionId, @Param("count") Integer count);

    /**
     * 查询某项目在指定日期区间内的可售场次（C 端日历视图）。
     */
    @Select("SELECT * FROM t_session "
            + "WHERE activity_id = #{activityId} AND deleted = 0 "
            + "  AND session_date BETWEEN #{startDate} AND #{endDate} "
            + "ORDER BY session_date, start_time")
    List<Session> listByActivityAndDateRange(@Param("activityId") Long activityId,
                                             @Param("startDate") LocalDate startDate,
                                             @Param("endDate") LocalDate endDate);

    /**
     * 是否存在同一项目、同一天、同一起始时间的场次（排期去重，与唯一索引呼应）。
     */
    @Select("SELECT COUNT(1) FROM t_session "
            + "WHERE activity_id = #{activityId} AND session_date = #{sessionDate} "
            + "  AND start_time = #{startTime} AND deleted = 0")
    int countDuplicated(@Param("activityId") Long activityId,
                        @Param("sessionDate") LocalDate sessionDate,
                        @Param("startTime") LocalTime startTime);

    /**
     * 把已过开场时间的场次批量置为「已结束(4)」，供定时任务调用。
     */
    @Update("UPDATE t_session SET status = 4 "
            + "WHERE deleted = 0 AND status IN (1, 2) "
            + "  AND CONCAT(session_date, ' ', start_time) < #{now}")
    int finishExpired(@Param("now") LocalDateTime now);

    /**
     * 统计某项目在售场次数，用于下架前的占用校验。
     */
    @Select("SELECT COUNT(1) FROM t_session "
            + "WHERE activity_id = #{activityId} AND deleted = 0 AND status IN (1, 2) "
            + "  AND CONCAT(session_date, ' ', start_time) > #{now}")
    int countFutureSessions(@Param("activityId") Long activityId,
                           @Param("now") LocalDateTime now);
}
