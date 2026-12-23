package com.slrp.common.result;

import lombok.Data;

import java.io.Serializable;

/**
 * 分页查询基类，供各服务的 Query DTO 继承。
 */
@Data
public class PageQuery implements Serializable {

    private static final long DEFAULT_PAGE_NUM = 1L;
    private static final long DEFAULT_PAGE_SIZE = 10L;
    private static final long MAX_PAGE_SIZE = 200L;

    /** 页码，从 1 开始 */
    private Long pageNum;

    /** 每页条数 */
    private Long pageSize;

    public long resolvePageNum() {
        return pageNum == null || pageNum < 1 ? DEFAULT_PAGE_NUM : pageNum;
    }

    public long resolvePageSize() {
        if (pageSize == null || pageSize < 1) {
            return DEFAULT_PAGE_SIZE;
        }
        return Math.min(pageSize, MAX_PAGE_SIZE);
    }

    /** 非 @RequestBody 的接口（@RequestParam 直接传 pageNum/pageSize）统一走这里归一化 */
    public static long safePageNum(Long pageNum) {
        return pageNum == null || pageNum < 1 ? DEFAULT_PAGE_NUM : pageNum;
    }

    /** 非 @RequestBody 的接口（@RequestParam 直接传 pageNum/pageSize）统一走这里归一化 */
    public static long safePageSize(Long pageSize) {
        if (pageSize == null || pageSize < 1) {
            return DEFAULT_PAGE_SIZE;
        }
        return Math.min(pageSize, MAX_PAGE_SIZE);
    }
}
