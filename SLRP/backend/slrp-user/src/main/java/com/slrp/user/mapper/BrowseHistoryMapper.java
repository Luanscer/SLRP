package com.slrp.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.slrp.user.entity.BrowseHistory;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

@Mapper
public interface BrowseHistoryMapper extends BaseMapper<BrowseHistory> {

    /**
     * 记录足迹：利用 uk_user_activity 唯一索引做 upsert，重复浏览只更新时间。
     */
    @Update("INSERT INTO t_browse_history(user_id, activity_id, venue_id, browse_time, create_time, update_time, deleted) " +
            "VALUES(#{userId}, #{activityId}, #{venueId}, #{now}, #{now}, #{now}, 0) " +
            "ON DUPLICATE KEY UPDATE browse_time = #{now}, venue_id = #{venueId}, update_time = #{now}, deleted = 0")
    int upsert(@Param("userId") Long userId,
               @Param("activityId") Long activityId,
               @Param("venueId") Long venueId,
               @Param("now") LocalDateTime now);
}
