package com.slrp.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.slrp.order.entity.Payment;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

/**
 * 支付记录 Mapper。
 */
@Mapper
public interface PaymentMapper extends BaseMapper<Payment> {

    /**
     * 标记支付成功。幂等：只有 status=0 的记录能被改成 1。
     */
    @Update("UPDATE t_payment SET status = 1, pay_time = #{payTime}, trade_no = #{tradeNo} " +
            "WHERE id = #{id} AND status = 0 AND deleted = 0")
    int markSuccess(@Param("id") Long id,
                    @Param("payTime") LocalDateTime payTime,
                    @Param("tradeNo") String tradeNo);

    /**
     * 标记已退款（支付流水侧）。
     */
    @Update("UPDATE t_payment SET status = 3, refund_time = #{refundTime} " +
            "WHERE order_id = #{orderId} AND status = 1 AND deleted = 0")
    int markRefunded(@Param("orderId") Long orderId, @Param("refundTime") LocalDateTime refundTime);
}
