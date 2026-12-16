package com.slrp.venue.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 项目详情页的日历格（37 格：前天 ~ 第 35 天，即 today-2 ~ today+34）。
 *
 * <p>四段规则（以前端展示为例，今天 = 7 月 1 日）：</p>
 * <ul>
 *   <li>{@link #DAY_PAST} 前天、昨天（6/29、6/30）：可看历史场次，不可下单</li>
 *   <li>{@link #DAY_ONSALE} 今天起 14 天（7/1 ~ 7/14）：正常展示场次，可下单</li>
 *   <li>{@link #DAY_COMING_SOON} 之后 7 天（7/15 ~ 7/21）：不展示场次，只显示开售时间，可订阅提醒</li>
 *   <li>{@link #DAY_UNKNOWN} 再之后 14 天（7/22 ~ 8/4）：只显示日期，信息列用 {@code ----} 占位</li>
 * </ul>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CalendarDayVO implements Serializable {

    public static final String DAY_PAST = "PAST";
    public static final String DAY_ONSALE = "ONSALE";
    public static final String DAY_COMING_SOON = "COMING_SOON";
    public static final String DAY_UNKNOWN = "UNKNOWN";

    private LocalDate date;

    /** PAST / ONSALE / COMING_SOON / UNKNOWN */
    private String dayType;

    /** 今天 / 明天 / 后天 / 昨天 / 前天 / MM-dd EEE */
    private String dateLabel;

    /** 周几，如「周一」 */
    private String weekday;

    /** 当天场次数（COMING_SOON / UNKNOWN 恒为 0） */
    private Integer sessionCount;

    /** 当天最低价（COMING_SOON / UNKNOWN 为 null） */
    private BigDecimal priceFrom;

    /** 剩余名额合计（COMING_SOON / UNKNOWN 为 null） */
    private Integer remainingSeats;

    /** 开售时间（仅 COMING_SOON 有值：该日期往前推 13 天的 00:00） */
    private LocalDateTime openTime;

    /** 当天场次列表（PAST / ONSALE 有值；COMING_SOON / UNKNOWN 为空） */
    private List<SessionVO> sessions;

    /** 是否可下单：仅 ONSALE 且场次本身可约 */
    private Boolean bookable;

    /** 是否已过开售时间（COMING_SOON 恒为 false，ONSALE 恒为 true） */
    private Boolean onSale;
}
