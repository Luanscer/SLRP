package com.slrp.venue.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 体验项目视图对象（列表与详情共用）。
 * <p>列表页只需要 coverImage / title / price / rating 等少量字段，
 * 详情页额外填充 images、description、场次日历等，用 detail 标志区分装配深度。</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ActivityVO implements Serializable {

    private Long id;

    private Long venueId;

    private String venueName;

    private String venueAddress;

    private Long categoryId;

    private String categoryName;

    private String title;

    private String subtitle;

    private String coverImage;

    /** 详情页才填充 */
    private List<String> images;

    private String description;

    private List<String> highlights;

    private Integer durationMinutes;

    private Integer minPeople;

    private Integer maxPeople;

    private BigDecimal price;

    private BigDecimal originalPrice;

    private Integer minGroupSize;

    private Long refundRuleId;

    private Integer advanceHours;

    private BigDecimal rating;

    private Integer reviewCount;

    private Integer soldCount;

    private Integer status;

    /** 距离（km），传入用户坐标时计算 */
    private Double distanceKm;

    private String distanceText;

    /** 最近可预约场次（列表页用于展示「今天 19:00 起」） */
    private String nextSessionText;

    /** 退改规则文案（详情页），如「开场前 24 小时以上免费退；…」 */
    private String refundRuleText;

    /** 收藏数（详情页） */
    private Long favoriteCount;

    private LocalDateTime createTime;

    /** 详情页才填充的场次日历（仅可订窗口内的场次，保留兼容） */
    private List<SessionVO> sessions;

    /** 详情页才填充的 37 格日历（前天 ~ 今天+34，含 PAST / ONSALE / COMING_SOON / UNKNOWN） */
    private List<CalendarDayVO> calendar;
}
