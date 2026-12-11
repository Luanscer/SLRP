package com.slrp.venue.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.slrp.common.mybatis.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 场次 —— 库存的核心载体。
 * <p>本平台与普通电商最大的差异：库存不挂在「项目」上，而是挂在「某天某时段」的场次上。
 * 一个项目一天可能有 3 个场次，每场 8 个名额，互不共享。</p>
 *
 * <p><b>防超卖的唯一手段</b>是下面这条单语句条件更新（见 {@code SessionMapper#deductSeats}）：</p>
 * <pre>
 * UPDATE t_session
 *    SET remaining_seats = remaining_seats - #{count}
 *  WHERE id = #{sessionId} AND remaining_seats >= #{count}
 * </pre>
 * <p>受影响行数为 0 即表示名额不足。若拆成「先 select 再 update」，
 * 两个并发事务会各自读到 3 个剩余名额并都认为够卖，最终超卖。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_session")
public class Session extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long activityId;

    /** 冗余门店 ID，便于按门店维度查场次 */
    private Long venueId;

    private LocalDate sessionDate;

    private LocalTime startTime;

    private LocalTime endTime;

    private Integer totalSeats;

    /** 剩余可售名额，扣减必须是原子条件更新 */
    private Integer remainingSeats;

    /** 本场次单价，可高于项目标准价（黄金时段） */
    private BigDecimal price;

    /** 最低成团人数，0 表示不拼场 */
    private Integer minGroupSize;

    /** 已预约名额（含未支付），用于成团判定；与 remaining_seats 互补 */
    private Integer bookedSeats;

    /** 已核销名额 */
    private Integer verifiedSeats;

    /** 1 开放 2 已满 3 停止 4 已结束 */
    private Integer status;

    private String remark;

    /** 乐观锁版本，辅助类更新使用（库存扣减不依赖它，靠条件更新） */
    @Version
    private Integer version;

    /* ---------- 非持久化字段 ---------- */

    /**
     * 场次开始的具体时刻，由 sessionDate + startTime 组合而来。
     */
    public LocalDateTime startDateTime() {
        if (sessionDate == null || startTime == null) {
            return null;
        }
        return LocalDateTime.of(sessionDate, startTime);
    }

    /**
     * 是否允许预约：开放状态、名额充足、且未过截止时间。
     *
     * @param cutoffMinutes 开场前多少分钟内禁止下单
     */
    public boolean bookable(int cutoffMinutes) {
        if (status == null || status != 1) {
            return false;
        }
        if (remainingSeats == null || remainingSeats <= 0) {
            return false;
        }
        LocalDateTime start = startDateTime();
        return start != null && LocalDateTime.now().plusMinutes(cutoffMinutes).isBefore(start);
    }
}
