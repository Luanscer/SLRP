package com.slrp.api.dto;

import lombok.Data;

/**
 * 开售提醒所需的项目摘要（跨服务查询，避免用户服务直接读场馆库）。
 */
@Data
public class ReminderActivityDTO {

    private Long activityId;

    private String title;

    private String coverImage;

    /** 项目是否在架：1 上架 0 下架 2 停售 */
    private Integer status;

    private String venueName;

    /** 门店状态：1 营业中 */
    private Integer venueStatus;
}
