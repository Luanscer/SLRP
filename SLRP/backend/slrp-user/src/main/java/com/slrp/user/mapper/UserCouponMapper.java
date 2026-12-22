package com.slrp.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.slrp.user.entity.UserCoupon;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

@Mapper
public interface UserCouponMapper extends BaseMapper<UserCoupon> {

    /**
     * 核销用户券：仅当状态为未使用且未过期时才更新成功。
     * <p>用条件更新而非「先查后改」，避免同一张券被两笔并发订单同时使用。</p>
     *
     * @return 受影响行数，1 表示核销成功
     */
    @Update("UPDATE t_user_coupon SET status = 1, order_no = #{orderNo}, used_time = #{now}, update_time = #{now} " +
            "WHERE id = #{id} AND user_id = #{userId} AND status = 0 AND end_time > #{now} AND deleted = 0")
    int useCoupon(@Param("id") Long id,
                  @Param("userId") Long userId,
                  @Param("orderNo") String orderNo,
                  @Param("now") LocalDateTime now);

    /**
     * 退回用户券：订单取消/退款时把券恢复为未使用。
     *
     * @return 受影响行数
     */
    @Update("UPDATE t_user_coupon SET status = 0, order_no = NULL, used_time = NULL, update_time = #{now} " +
            "WHERE order_no = #{orderNo} AND status = 1 AND deleted = 0")
    int restoreCoupon(@Param("orderNo") String orderNo, @Param("now") LocalDateTime now);

    /**
     * 某券模板已领取张数（含已使用 / 已过期，不含已逻辑删除的记录）。
     */
    @Select("SELECT COUNT(*) FROM t_user_coupon WHERE coupon_id = #{couponId} AND deleted = 0")
    long countByCouponId(@Param("couponId") Long couponId);

    /**
     * 某券模板已核销张数。
     */
    @Select("SELECT COUNT(*) FROM t_user_coupon WHERE coupon_id = #{couponId} AND status = 1 AND deleted = 0")
    long countUsedByCouponId(@Param("couponId") Long couponId);

    /**
     * 批量把已过期但状态仍为未使用的券标记为已过期（定时任务调用）。
     */
    @Update("UPDATE t_user_coupon SET status = 2, update_time = #{now} " +
            "WHERE status = 0 AND end_time <= #{now} AND deleted = 0")
    int expireCoupons(@Param("now") LocalDateTime now);
}
