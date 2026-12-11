package com.slrp.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.slrp.order.entity.LocalMessage;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 本地消息 Mapper。
 */
@Mapper
public interface LocalMessageMapper extends BaseMapper<LocalMessage> {

    /**
     * 待投递消息：status=0 且到了重试时间。走 idx_status_retry 索引。
     */
    @Select("SELECT * FROM t_local_message WHERE status = 0 " +
            "AND (next_retry IS NULL OR next_retry <= #{now}) AND deleted = 0 " +
            "ORDER BY id LIMIT #{limit}")
    List<LocalMessage> listPending(@Param("now") LocalDateTime now, @Param("limit") int limit);

    @Update("UPDATE t_local_message SET status = 1 WHERE id = #{id} AND deleted = 0")
    int markSuccess(@Param("id") Long id);

    @Update("UPDATE t_local_message SET status = 2, retry_count = #{retryCount}, error_msg = #{error} " +
            "WHERE id = #{id} AND deleted = 0")
    int markDead(@Param("id") Long id, @Param("retryCount") Integer retryCount, @Param("error") String error);

    @Update("UPDATE t_local_message SET retry_count = #{retryCount}, next_retry = #{nextRetry}, " +
            "error_msg = #{error} WHERE id = #{id} AND deleted = 0")
    int markRetry(@Param("id") Long id,
                  @Param("retryCount") Integer retryCount,
                  @Param("nextRetry") LocalDateTime nextRetry,
                  @Param("error") String error);
}
