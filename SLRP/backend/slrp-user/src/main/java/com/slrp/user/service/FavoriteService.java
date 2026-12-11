package com.slrp.user.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.slrp.common.exception.BizException;
import com.slrp.common.result.ResultCode;
import com.slrp.user.entity.BrowseHistory;
import com.slrp.user.entity.Favorite;
import com.slrp.user.mapper.BrowseHistoryMapper;
import com.slrp.user.mapper.FavoriteMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 收藏与浏览足迹。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FavoriteService {

    private final FavoriteMapper favoriteMapper;
    private final BrowseHistoryMapper browseHistoryMapper;

    /* ==================== 收藏 ==================== */

    /**
     * 收藏 / 取消收藏（幂等切换）。
     * <p>依赖 uk_user_activity，并发重复请求由数据库唯一索引兜底。</p>
     *
     * @return true 表示当前为已收藏
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean toggle(Long userId, Long activityId) {
        if (activityId == null) {
            throw new BizException(ResultCode.PARAM_ERROR, "项目 ID 不能为空");
        }
        Favorite exists = favoriteMapper.selectOne(new LambdaQueryWrapper<Favorite>()
                .eq(Favorite::getUserId, userId)
                .eq(Favorite::getActivityId, activityId));
        if (exists != null) {
            favoriteMapper.deleteById(exists.getId());
            return false;
        }
        Favorite favorite = new Favorite();
        favorite.setUserId(userId);
        favorite.setActivityId(activityId);
        try {
            favoriteMapper.insert(favorite);
        } catch (DuplicateKeyException e) {
            // 并发下另一个请求已插入，视为已收藏
            log.debug("收藏并发重复 userId={} activityId={}", userId, activityId);
        }
        return true;
    }

    public boolean isFavorite(Long userId, Long activityId) {
        if (userId == null || activityId == null) {
            return false;
        }
        Long count = favoriteMapper.selectCount(new LambdaQueryWrapper<Favorite>()
                .eq(Favorite::getUserId, userId)
                .eq(Favorite::getActivityId, activityId));
        return count != null && count > 0;
    }

    public Page<Favorite> page(Long userId, long pageNum, long pageSize) {
        return favoriteMapper.selectPage(new Page<>(pageNum, pageSize),
                new LambdaQueryWrapper<Favorite>()
                        .eq(Favorite::getUserId, userId)
                        .orderByDesc(Favorite::getId));
    }

    /**
     * 统计某项目的收藏数，供项目详情页展示热度。
     */
    public Long countByActivity(Long activityId) {
        return favoriteMapper.selectCount(new LambdaQueryWrapper<Favorite>()
                .eq(Favorite::getActivityId, activityId));
    }

    /* ==================== 足迹 ==================== */

    @Transactional(rollbackFor = Exception.class)
    public void recordBrowse(Long userId, Long activityId, Long venueId) {
        if (userId == null || activityId == null) {
            return;
        }
        browseHistoryMapper.upsert(userId, activityId, venueId, LocalDateTime.now());
    }

    public List<BrowseHistory> recentBrowse(Long userId, int limit) {
        return browseHistoryMapper.selectList(new LambdaQueryWrapper<BrowseHistory>()
                .eq(BrowseHistory::getUserId, userId)
                .orderByDesc(BrowseHistory::getBrowseTime)
                .last("LIMIT " + Math.max(1, Math.min(limit, 50))));
    }

    @Transactional(rollbackFor = Exception.class)
    public void clearBrowse(Long userId) {
        browseHistoryMapper.delete(new LambdaQueryWrapper<BrowseHistory>()
                .eq(BrowseHistory::getUserId, userId));
    }
}
