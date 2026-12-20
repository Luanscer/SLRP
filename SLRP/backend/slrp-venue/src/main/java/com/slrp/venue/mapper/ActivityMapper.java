package com.slrp.venue.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.slrp.venue.entity.Activity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;
import java.util.Map;

@Mapper
public interface ActivityMapper extends BaseMapper<Activity> {

    /**
     * 按门店批量统计在售项目数。
     * <p>门店列表页每个卡片都要显示「N 个项目」，若逐个门店 count 就是 N+1 查询，
     * 因此用一次 GROUP BY 拿到全部结果，再在内存里回填。</p>
     * <p>只统计 status = 1（上架）的项目：下架或不存在的项目不该出现在门店卡片上，
     * 否则用户点进去会发现没有可预约的项目。</p>
     */
    @Select("<script>"
            + "SELECT venue_id AS venue_id, COUNT(*) AS cnt FROM t_activity "
            + "WHERE status = 1 AND deleted = 0 AND venue_id IN "
            + "<foreach collection='venueIds' item='vid' open='(' separator=',' close=')'>#{vid}</foreach> "
            + "GROUP BY venue_id"
            + "</script>")
    List<Map<String, Object>> countOnSaleByVenueIds(@Param("venueIds") List<Long> venueIds);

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

    /**
     * 评价评分被修改后按差值校准均分。
     * <p>rating 存的是两位小数的「均值」，评分总和 = rating * review_count。
     * 新均值 = (rating * review_count + delta) / review_count，再用 GREATEST/LEAST
     * 夹到 [1, 5] 防止四舍五入误差累积出界；review_count 为 0 时不动。</p>
     */
    @Update("UPDATE t_activity SET rating = LEAST(5.00, GREATEST(1.00, "
            + "ROUND((rating * review_count + #{delta}) / review_count, 2))) "
            + "WHERE id = #{activityId} AND deleted = 0 AND review_count > 0")
    int adjustReviewScore(@Param("activityId") Long activityId, @Param("delta") Integer delta);
}
