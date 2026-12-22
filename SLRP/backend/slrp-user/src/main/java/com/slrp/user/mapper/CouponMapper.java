package com.slrp.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.slrp.user.entity.Coupon;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface CouponMapper extends BaseMapper<Coupon> {

    /**
     * 行锁读取券模板：领券时先锁住模板行，串行化同一张券的领取，
     * 让「查已领张数 → 扣库存 → 插入用户券」在并发下也不会超过每人限领。
     */
    @Select("SELECT * FROM t_coupon WHERE id = #{couponId} AND deleted = 0 FOR UPDATE")
    Coupon selectByIdForUpdate(@Param("couponId") Long couponId);

    /**
     * 原子扣减库存：只有剩余数量 > 0 时才成功，避免并发领券超发。
     *
     * @return 受影响行数，1 表示领取成功
     */
    @Update("UPDATE t_coupon SET remain_count = remain_count - 1 " +
            "WHERE id = #{couponId} AND remain_count > 0 AND deleted = 0")
    int deductStock(@Param("couponId") Long couponId);

    /**
     * 归还库存（订单取消时用户券退回，库存同步返还）。
     */
    @Update("UPDATE t_coupon SET remain_count = remain_count + 1 WHERE id = #{couponId} AND deleted = 0")
    int restoreStock(@Param("couponId") Long couponId);
}
