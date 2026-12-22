package com.slrp.user.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.slrp.common.exception.BizException;
import com.slrp.common.result.PageResult;
import com.slrp.common.result.ResultCode;
import com.slrp.user.dto.NotificationVO;
import com.slrp.user.entity.Notification;
import com.slrp.user.mapper.NotificationMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 站内消息。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    public static final String TYPE_SYSTEM = "SYSTEM";
    public static final String TYPE_SALE = "SALE";

    /** 与 t_notification 列长一致：title VARCHAR(100)、content VARCHAR(500)、link VARCHAR(255)。 */
    private static final int MAX_TITLE = 100;
    private static final int MAX_CONTENT = 500;
    private static final int MAX_LINK = 255;

    private final NotificationMapper notificationMapper;

    /**
     * 发送一条站内消息（调用方决定措辞）。
     * <p>标题/正文/链接超长时按列长安全截断（保留省略号），避免 MySQL 报
     * Data truncation 导致整条消息发送失败。</p>
     */
    public void send(Long userId, String type, String title, String content, String link, Long bizId) {
        Notification n = new Notification();
        n.setUserId(userId);
        n.setType(type == null ? TYPE_SYSTEM : type);
        n.setTitle(truncate(title, MAX_TITLE));
        n.setContent(truncate(content, MAX_CONTENT));
        n.setLink(truncate(link, MAX_LINK));
        n.setBizId(bizId);
        n.setReadFlag(0);
        notificationMapper.insert(n);
    }

    /** 按字符数截断，超长时以「…」结尾；不拆开代理对（emoji）。 */
    private static String truncate(String s, int max) {
        if (s == null) {
            return "";
        }
        if (s.length() <= max) {
            return s;
        }
        int end = max - 1;
        if (end > 0 && Character.isHighSurrogate(s.charAt(end - 1))) {
            end--;
        }
        return s.substring(0, end) + "…";
    }

    public long unreadCount(Long userId) {
        Long c = notificationMapper.selectCount(new LambdaQueryWrapper<Notification>()
                .eq(Notification::getUserId, userId)
                .eq(Notification::getReadFlag, 0));
        return c == null ? 0L : c;
    }

    public PageResult<NotificationVO> page(Long userId, Integer readFlag, long pageNum, long pageSize) {
        try {
            long current = Math.max(1, pageNum);
            long size = Math.min(Math.max(1, pageSize), 200);
            Page<Notification> page = notificationMapper.selectPage(new Page<>(current, size),
                    new LambdaQueryWrapper<Notification>()
                            .eq(Notification::getUserId, userId)
                            .eq(readFlag != null, Notification::getReadFlag, readFlag)
                            .orderByDesc(Notification::getCreateTime)
                            .orderByDesc(Notification::getId));
            List<NotificationVO> records = page.getRecords().stream().map(n -> {
                NotificationVO vo = new NotificationVO();
                BeanUtils.copyProperties(n, vo);
                return vo;
            }).collect(Collectors.toList());
            return PageResult.of(page.getCurrent(), page.getSize(), page.getTotal(), records);
        } catch (Exception e) {
            log.error("分页查询站内消息失败 userId={}", userId, e);
            throw new BizException(ResultCode.SYSTEM_ERROR, "消息查询失败，请稍后重试");
        }
    }

    /** 标记单条已读；只能操作自己的消息。 */
    @Transactional(rollbackFor = Exception.class)
    public void markRead(Long userId, Long id) {
        Notification n = notificationMapper.selectById(id);
        if (n == null || !userId.equals(n.getUserId())) {
            throw new BizException(ResultCode.NOT_FOUND, "消息不存在");
        }
        if (n.getReadFlag() != null && n.getReadFlag() == 1) {
            return;
        }
        notificationMapper.update(null, new LambdaUpdateWrapper<Notification>()
                .eq(Notification::getId, id)
                .eq(Notification::getUserId, userId)
                .eq(Notification::getReadFlag, 0)
                .set(Notification::getReadFlag, 1)
                .set(Notification::getReadTime, LocalDateTime.now()));
    }

    /** 全部标记已读。 */
    @Transactional(rollbackFor = Exception.class)
    public void markAllRead(Long userId) {
        notificationMapper.update(null, new LambdaUpdateWrapper<Notification>()
                .eq(Notification::getUserId, userId)
                .eq(Notification::getReadFlag, 0)
                .set(Notification::getReadFlag, 1)
                .set(Notification::getReadTime, LocalDateTime.now()));
    }
}
