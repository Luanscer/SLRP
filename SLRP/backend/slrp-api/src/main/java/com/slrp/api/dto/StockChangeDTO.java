package com.slrp.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 库存扣减/回滚请求（跨服务）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StockChangeDTO implements Serializable {

    /** 场次 ID */
    private Long sessionId;

    /** 变动数量（正数扣减、正数回滚由操作类型区分） */
    private Integer count;

    /** 关联订单号，用于幂等与排障 */
    private String orderNo;

    /** 是否回滚（true 表示归还名额） */
    private Boolean rollback;

    /** 场次单价（回滚时用于生成退款金额参考，可空） */
    private BigDecimal price;
}
