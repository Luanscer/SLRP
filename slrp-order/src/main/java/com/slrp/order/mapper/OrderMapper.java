package com.slrp.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.slrp.order.entity.Order;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 订单 Mapper。
 * <p>所有状态流转都用「带前置状态条件的 UPDATE」，靠影响行数判断是否抢到状态变更，
 * 而不是「先 select 再 update」——后者在并发下会出现双重支付/重复核销。</p>
 */
@Mapper
public interface OrderMapper extends BaseMapper<Order> {

    /**
     * 支付成功：待支付(0) → 待使用(1)。
     * <p>WHERE 里带 status=0，若已被超时任务改成已取消(2) 则影响 0 行，支付回调可据此退款。</p>
     */
    @Update("UPDATE t_order SET status = 1, pay_time = #{payTime} " +
            "WHERE id = #{orderId} AND status = 0 AND deleted = 0")
    int markPaid(@Param("orderId") Long orderId, @Param("payTime") LocalDateTime payTime);

    /**
     * 取消订单：待支付(0) → 已取消(2)。
     */
    @Update("UPDATE t_order SET status = 2, cancel_time = #{cancelTime}, cancel_reason = #{reason} " +
            "WHERE id = #{orderId} AND status = 0 AND deleted = 0")
    int markCancelled(@Param("orderId") Long orderId,
                      @Param("cancelTime") LocalDateTime cancelTime,
                      @Param("reason") String reason);

    /**
     * 核销：待使用(1) → 已完成(3)。
     */
    @Update("UPDATE t_order SET status = 3, verify_time = #{verifyTime}, verifier_id = #{verifierId}, " +
            "finish_time = #{verifyTime} " +
            "WHERE id = #{orderId} AND status = 1 AND deleted = 0")
    int markVerified(@Param("orderId") Long orderId,
                     @Param("verifierId") Long verifierId,
                     @Param("verifyTime") LocalDateTime verifyTime);

    /**
     * 申请退款：待使用(1) → 退款中(5)。
     */
    @Update("UPDATE t_order SET status = 5 WHERE id = #{orderId} AND status = 1 AND deleted = 0")
    int markRefunding(@Param("orderId") Long orderId);

    /**
     * 退款通过：退款中(5) → 已退款(6)。
     */
    @Update("UPDATE t_order SET status = 6, cancel_time = #{time}, cancel_reason = #{reason} " +
            "WHERE id = #{orderId} AND status = 5 AND deleted = 0")
    int markRefunded(@Param("orderId") Long orderId,
                     @Param("time") LocalDateTime time,
                     @Param("reason") String reason);

    /**
     * 退款驳回：退款中(5) → 待使用(1)。
     */
    @Update("UPDATE t_order SET status = 1 WHERE id = #{orderId} AND status = 5 AND deleted = 0")
    int markRefundRejected(@Param("orderId") Long orderId);

    /**
     * 评价完成：已完成(3) → 已评价(4)。
     */
    @Update("UPDATE t_order SET status = 4 WHERE id = #{orderId} AND status = 3 AND deleted = 0")
    int markReviewed(@Param("orderId") Long orderId);

    /**
     * 超时未支付订单扫描用的候选集（含状态过滤，走 idx_expire 索引）。
     */
    @org.apache.ibatis.annotations.Select(
            "SELECT * FROM t_order WHERE status = 0 AND expire_time <= #{now} AND deleted = 0 LIMIT #{limit}")
    List<Order> listExpiredUnpaid(@Param("now") LocalDateTime now, @Param("limit") int limit);

    /**
     * 某场次的有效订单占位人数（待使用 + 已完成 + 已评价 + 退款中）。
     * <p>拼场成团判定用：这些状态代表用户确实占了这个名额。</p>
     */
    @org.apache.ibatis.annotations.Select(
            "SELECT COALESCE(SUM(people_count), 0) FROM t_order " +
                    "WHERE session_id = #{sessionId} AND status IN (1,3,4,5) AND deleted = 0")
    int sumActivePeopleBySession(@Param("sessionId") Long sessionId);

    /**
     * 某项目下已支付订单数（防止对同一场次重复下单的辅助校验）。
     */
    @org.apache.ibatis.annotations.Select(
            "SELECT COUNT(*) FROM t_order WHERE session_id = #{sessionId} AND user_id = #{userId} " +
                    "AND status IN (0,1,3,4,5) AND deleted = 0")
    int countUserActiveBySession(@Param("sessionId") Long sessionId, @Param("userId") Long userId);

    /**
     * 成交额汇总（管理端总览）。只统计真正成交的状态：待使用/已完成/已评价。
     * <p>用 SQL 聚合而不是把订单查出来在内存 sum，后者在数据量上来后会 OOM。</p>
     */
    @org.apache.ibatis.annotations.Select(
            "<script>SELECT COALESCE(SUM(pay_amount), 0) FROM t_order " +
                    "WHERE status IN (1,3,4) AND deleted = 0" +
                    "<if test='from != null'> AND create_time &gt;= #{from}</if>" +
                    "<if test='to != null'> AND create_time &lt;= #{to}</if>" +
                    "</script>")
    java.math.BigDecimal sumPayAmount(@Param("from") LocalDateTime from,
                                      @Param("to") LocalDateTime to);

    /**
     * 指定门店集合内的成交额（商家看板）。
     * <p>用 {@code <foreach>} 拼 IN，而不是在 Java 里把订单查出来累加。</p>
     */
    @org.apache.ibatis.annotations.Select(
            "<script>SELECT COALESCE(SUM(pay_amount), 0) FROM t_order " +
                    "WHERE status IN (1,3,4) AND deleted = 0 AND venue_id IN " +
                    "<foreach collection='venueIds' item='vid' open='(' separator=',' close=')'>#{vid}</foreach>" +
                    "<if test='from != null'> AND create_time &gt;= #{from}</if>" +
                    "<if test='to != null'> AND create_time &lt;= #{to}</if>" +
                    "</script>")
    java.math.BigDecimal sumPayAmountByVenues(@Param("venueIds") List<Long> venueIds,
                                              @Param("from") LocalDateTime from,
                                              @Param("to") LocalDateTime to);

    /**
     * 成交额按日聚合（平台总览趋势图）。
     *
     * <p><b>为什么在 SQL 里 GROUP BY 而不是查出来在 Java 里分组</b>：趋势图默认 30 天，
     * 订单量上万后一次性拉出来分组既慢又占内存；数据库做分组只返回 30 行。
     * 另外<b>必须按 date 补零</b>（没有成交额的那天也要出现在图上），这一步放在 Service 层做。</p>
     *
     * <p>返回的 key 是 {@code stat_date} / {@code amount}，用 Map 接收可避免为一个内部结构
     * 单独建 DTO；取值时注意 key 是下划线原样，不受 map-underscore-to-camel-case 影响。</p>
     */
    @org.apache.ibatis.annotations.Select(
            "<script>SELECT DATE(create_time) AS stat_date, COALESCE(SUM(pay_amount), 0) AS amount " +
                    "FROM t_order WHERE status IN (1,3,4) AND deleted = 0 " +
                    "<if test='from != null'> AND create_time &gt;= #{from}</if>" +
                    "<if test='to != null'> AND create_time &lt;= #{to}</if>" +
                    " GROUP BY DATE(create_time) ORDER BY stat_date</script>")
    List<java.util.Map<String, Object>> sumPayAmountByDay(@Param("from") LocalDateTime from,
                                                          @Param("to") LocalDateTime to);
}
