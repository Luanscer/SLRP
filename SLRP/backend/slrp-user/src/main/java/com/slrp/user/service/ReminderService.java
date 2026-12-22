package com.slrp.user.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.slrp.api.client.VenueClient;
import com.slrp.api.dto.ReminderActivityDTO;
import com.slrp.common.constant.CommonConstants;
import com.slrp.common.exception.BizException;
import com.slrp.common.result.Result;
import com.slrp.common.result.ResultCode;
import com.slrp.user.entity.SaleReminder;
import com.slrp.user.mapper.SaleReminderMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 开售提醒：用户 + 项目 + 日期 维度订阅。
 * <p>只有日历里「未开售」（COMING_SOON）的日期可订阅；订阅后到该日期开始可订
 * 的当天（日期 - (可订窗口-1) 的 0 点）由定时任务生成站内消息。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReminderService {

    private final SaleReminderMapper saleReminderMapper;
    private final NotificationService notificationService;
    private final VenueClient venueClient;

    /* ==================== 订阅 / 取消 ==================== */

    @Transactional(rollbackFor = Exception.class)
    public void subscribe(Long userId, Long activityId, LocalDate remindDate) {
        validateDate(remindDate);
        checkRemindable(activityId, remindDate);

        SaleReminder exists = saleReminderMapper.selectOne(new LambdaQueryWrapper<SaleReminder>()
                .eq(SaleReminder::getUserId, userId)
                .eq(SaleReminder::getActivityId, activityId)
                .eq(SaleReminder::getRemindDate, remindDate));
        if (exists != null) {
            return; // 幂等
        }
        SaleReminder r = new SaleReminder();
        r.setUserId(userId);
        r.setActivityId(activityId);
        r.setRemindDate(remindDate);
        r.setNotified(0);
        try {
            saleReminderMapper.insert(r);
        } catch (DuplicateKeyException e) {
            log.debug("提醒订阅并发重复 userId={} activityId={} date={}", userId, activityId, remindDate);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long userId, Long activityId, LocalDate remindDate) {
        saleReminderMapper.physicalDelete(userId, activityId, remindDate);
    }

    /** 我的订阅日期（某项目），供详情页回显。 */
    public List<LocalDate> listDates(Long userId, Long activityId) {
        List<SaleReminder> list = saleReminderMapper.selectList(new LambdaQueryWrapper<SaleReminder>()
                .eq(SaleReminder::getUserId, userId)
                .eq(SaleReminder::getActivityId, activityId)
                .eq(SaleReminder::getNotified, 0));
        List<LocalDate> dates = new ArrayList<>();
        for (SaleReminder r : list) {
            dates.add(r.getRemindDate());
        }
        return dates;
    }

    /* ==================== 校验 ==================== */

    private void validateDate(LocalDate remindDate) {
        if (remindDate == null) {
            throw new BizException(ResultCode.PARAM_ERROR, "提醒日期不能为空");
        }
        LocalDate today = LocalDate.now();
        LocalDate onSaleEnd = today.plusDays(CommonConstants.BOOKING_WINDOW_DAYS - 1L);
        LocalDate comingEnd = onSaleEnd.plusDays(CommonConstants.SALE_REMIND_DAYS);
        if (remindDate.isBefore(today) || remindDate.isAfter(comingEnd)) {
            throw new BizException(ResultCode.PARAM_ERROR, "该日期不支持设置开售提醒");
        }
        if (!remindDate.isAfter(onSaleEnd)) {
            throw new BizException(ResultCode.PARAM_ERROR, "该日期已开售，无需设置提醒");
        }
    }

    /** 跨服务查询项目与门店是否仍可售；任何查询失败都拒绝订阅，避免发出无效提醒。 */
    private void checkRemindable(Long activityId, LocalDate remindDate) {
        Result<ReminderActivityDTO> res = venueClient.getReminderInfo(activityId);
        if (res == null || !res.isSuccess() || res.getData() == null) {
            throw new BizException(ResultCode.SYSTEM_ERROR,
                    res == null ? "场馆服务暂不可用，请稍后重试"
                            : (res.getMessage() == null ? "项目不存在" : res.getMessage()));
        }
        ReminderActivityDTO a = res.getData();
        if (a.getStatus() == null || a.getStatus() != 1) {
            throw new BizException(ResultCode.ACTIVITY_OFFLINE, "体验项目已下架");
        }
        if (a.getVenueStatus() == null || a.getVenueStatus() != 1) {
            throw new BizException(ResultCode.VENUE_OFFLINE, "门店已下线");
        }
        // 再校验一次开售窗口（场馆服务也按同一常量计算，防止两边时钟偏差导致可订阅「已开售」日期）
        LocalDate onSaleEnd = LocalDate.now().plusDays(CommonConstants.BOOKING_WINDOW_DAYS - 1L);
        if (!remindDate.isAfter(onSaleEnd)) {
            throw new BizException(ResultCode.PARAM_ERROR, "该日期已开售，无需设置提醒");
        }
    }

    /* ==================== 定时发送 ==================== */

    /**
     * 找出「今天正好成为可订窗口第一天」的订阅：remindDate - (窗口-1) == today。
     * 对每条生成一条站内消息并置 notified=1。
     *
     * <p>逐条独立提交，不做整批事务：某一条发送失败不会回滚其他条目的已发送状态；
     * 场馆服务暂时不可用时保留 notified=0，下一分钟重试；项目已下架/门店已下线
     * 才把 notified 置 1（以后不再打扰用户）。</p>
     *
     * @return 本次处理条数
     */
    public int dispatchDue() {
        LocalDate today = LocalDate.now();
        LocalDate targetRemindDate = today.plusDays(CommonConstants.BOOKING_WINDOW_DAYS - 1L);

        List<SaleReminder> due = saleReminderMapper.selectList(new LambdaQueryWrapper<SaleReminder>()
                .eq(SaleReminder::getRemindDate, targetRemindDate)
                .eq(SaleReminder::getNotified, 0));
        int sent = 0;
        for (SaleReminder r : due) {
            try {
                sent += dispatchOne(r);
            } catch (Exception e) {
                // 单条失败不影响其他订阅
                log.warn("开售提醒发送失败 id={} userId={} activityId={}",
                        r.getId(), r.getUserId(), r.getActivityId(), e);
            }
        }
        return sent;
    }

    private int dispatchOne(SaleReminder r) {
        // 先查项目信息：场馆服务暂时不可用时不动 notified，下一分钟重试
        Result<ReminderActivityDTO> res = venueClient.getReminderInfo(r.getActivityId());
        if (res == null || !res.isSuccess() || res.getData() == null) {
            log.warn("开售提醒跳过（场馆服务暂不可用）id={} activityId={} msg={}",
                    r.getId(), r.getActivityId(), res == null ? "无响应" : res.getMessage());
            return 0;
        }
        ReminderActivityDTO a = res.getData();
        if (a.getStatus() == null || a.getStatus() != 1
                || a.getVenueStatus() == null || a.getVenueStatus() != 1) {
            // 项目已下架/门店已下线：永久置已处理，不打扰用户
            saleReminderMapper.update(null, new LambdaUpdateWrapper<SaleReminder>()
                    .eq(SaleReminder::getId, r.getId())
                    .eq(SaleReminder::getNotified, 0)
                    .set(SaleReminder::getNotified, 1)
                    .set(SaleReminder::getNotifyTime, LocalDateTime.now()));
            return 0;
        }
        // 条件更新抢占，避免多实例/重入重复发送
        int rows = saleReminderMapper.update(null, new LambdaUpdateWrapper<SaleReminder>()
                .eq(SaleReminder::getId, r.getId())
                .eq(SaleReminder::getNotified, 0)
                .set(SaleReminder::getNotified, 1)
                .set(SaleReminder::getNotifyTime, LocalDateTime.now()));
        if (rows == 0) {
            return 0;
        }
        try {
            String name = brief(a.getTitle(), 70);
            String dateText = r.getRemindDate().getMonthValue() + "月" + r.getRemindDate().getDayOfMonth() + "日";
            String title = "「" + name + "」" + dateText + "场次已开售";
            String content = "您订阅的「" + brief(a.getTitle(), 60) + "」" + dateText
                    + "场次现已开放预约，可前往项目详情选择场次下单。";
            notificationService.send(r.getUserId(), NotificationService.TYPE_SALE, title, content,
                    "/activity/" + r.getActivityId(), r.getActivityId());
            return 1;
        } catch (Exception e) {
            // 发送失败：退回未通知状态，下一分钟重试
            saleReminderMapper.update(null, new LambdaUpdateWrapper<SaleReminder>()
                    .eq(SaleReminder::getId, r.getId())
                    .eq(SaleReminder::getNotified, 1)
                    .set(SaleReminder::getNotified, 0)
                    .set(SaleReminder::getNotifyTime, null));
            throw e;
        }
    }

    /** 项目名过长时截短，保证标题/正文里的日期与结论不被列长截断掉。 */
    private static String brief(String s, int max) {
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
}
