package com.slrp.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.slrp.order.entity.Refund;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

/**
 * 退款 Mapper。
 */
@Mapper
public interface RefundMapper extends BaseMapper<Refund> {

    /**
     * 审核通过。条件更新保证同一退款单不会被审核两次。
     */
    @Update("UPDATE t_refund SET status = 1, audit_user_id = #{auditUserId}, audit_time = #{now}, " +
            "audit_remark = #{remark}, refund_time = #{now} " +
            "WHERE id = #{id} AND status = 0 AND deleted = 0")
    int approve(@Param("id") Long id,
                @Param("auditUserId") Long auditUserId,
                @Param("remark") String remark,
                @Param("now") LocalDateTime now);

    /**
     * 审核驳回。
     */
    @Update("UPDATE t_refund SET status = 2, audit_user_id = #{auditUserId}, audit_time = #{now}, " +
            "audit_remark = #{remark} WHERE id = #{id} AND status = 0 AND deleted = 0")
    int reject(@Param("id") Long id,
               @Param("auditUserId") Long auditUserId,
               @Param("remark") String remark,
               @Param("now") LocalDateTime now);
}
