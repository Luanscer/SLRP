package com.slrp.venue.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.slrp.venue.entity.RefundRule;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface RefundRuleMapper extends BaseMapper<RefundRule> {

    /**
     * 按「项目优先、门店次之、平台默认兜底」的优先级取规则集合。
     * <p>返回后由 service 依据实际提前小时数匹配区间。</p>
     */
    @Select("SELECT * FROM t_refund_rule "
            + "WHERE deleted = 0 AND status = 1 "
            + "  AND (activity_id = #{activityId} "
            + "       OR (activity_id IS NULL AND venue_id = #{venueId}) "
            + "       OR (activity_id IS NULL AND venue_id IS NULL)) "
            + "ORDER BY activity_id IS NULL, venue_id IS NULL, min_hours_before DESC")
    List<RefundRule> listEffective(@Param("activityId") Long activityId,
                                   @Param("venueId") Long venueId);
}
