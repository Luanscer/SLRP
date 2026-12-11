package com.slrp.venue.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.slrp.venue.entity.Activity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface ActivityMapper extends BaseMapper<Activity> {

    /**
     * 累加销量。核销成功后调用。
     * <p>用 {@code sold_count = sold_count + #{count}} 而不是「查出来加一再写回」，
     * 避免并发下丢失更新。</p>
     */
    @Update("UPDATE t_activity SET sold_count = sold_count + #{count} "
            + "WHERE id = #{activityId} AND deleted = 0")
    int increaseSold(@Param("activityId") Long activityId, @Param("count") Integer count);

    /**
     * 累加评价数与重算评分。
     * <p>评分采用「旧总分 + 新评分」的滚动平均，避免每次全表聚合。</p>
     */
    @Update("UPDATE t_activity SET review_count = review_count + 1, "
            + "rating = ROUND((rating * review_count + #{score}) / (review_count + 1), 2) "
            + "WHERE id = #{activityId} AND deleted = 0")
    int addReview(@Param("activityId") Long activityId, @Param("score") Integer score);
}
