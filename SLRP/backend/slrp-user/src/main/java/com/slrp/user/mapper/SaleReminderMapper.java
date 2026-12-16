package com.slrp.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.slrp.user.entity.SaleReminder;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;

@Mapper
public interface SaleReminderMapper extends BaseMapper<SaleReminder> {

    /**
     * 物理删除一条订阅。
     * <p>t_sale_reminder 有唯一索引 uk_user_activity_date(user_id, activity_id, remind_date)，
     * 不含 deleted 列：若用逻辑删除，取消后再次订阅同一天会撞唯一索引导致订阅静默失败。
     * 开售提醒是一次性订阅，取消后没有保留价值，故按物理删除处理。</p>
     */
    @Delete("delete from t_sale_reminder where user_id = #{userId} and activity_id = #{activityId} and remind_date = #{remindDate}")
    int physicalDelete(@Param("userId") Long userId, @Param("activityId") Long activityId,
                       @Param("remindDate") LocalDate remindDate);
}
