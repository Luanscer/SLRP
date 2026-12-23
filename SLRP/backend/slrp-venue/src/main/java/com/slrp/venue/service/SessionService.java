package com.slrp.venue.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.slrp.api.dto.SessionDTO;
import com.slrp.api.dto.StockChangeDTO;
import com.slrp.common.constant.CommonConstants;
import com.slrp.common.exception.BizException;
import com.slrp.common.result.ResultCode;
import com.slrp.venue.dto.CalendarDayVO;
import com.slrp.venue.dto.SessionSaveDTO;
import com.slrp.venue.dto.SessionTemplateSaveDTO;
import com.slrp.venue.dto.SessionVO;
import com.slrp.venue.entity.Activity;
import com.slrp.venue.entity.Session;
import com.slrp.venue.entity.SessionTemplate;
import com.slrp.venue.entity.Venue;
import com.slrp.venue.mapper.ActivityMapper;
import com.slrp.venue.mapper.SessionMapper;
import com.slrp.venue.mapper.SessionTemplateMapper;
import com.slrp.venue.mapper.VenueMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 场次与库存服务 —— 本系统的技术核心。
 *
 * <p><b>库存模型</b>：库存挂在场次上（{@code t_session.remaining_seats}），
 * 一个项目某天某时段有独立的一批名额。</p>
 *
 * <p><b>防超卖</b>：扣减只走 {@link SessionMapper#deductSeats} 这一条条件更新 SQL，
 * 绝不允许「先 select 判断再 update」。</p>
 *
 * <p><b>为什么这里没有分布式锁</b>：条件是写在 WHERE 里的，
 * 数据库行锁天然把并发串行化到「判断+更新」这一条语句内部，
 * 比在应用层加 Redis 分布式锁更轻、更可靠（锁会因超时/宕机而失效，条件更新不会）。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SessionService {

    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATE_LABEL = DateTimeFormatter.ofPattern("MM-dd EEE");

    /** 场次开始前多少分钟内不允许下单，与 application.yml 保持一致 */
    private static final int CUTOFF_MINUTES = 30;

    /** 允许提前预约的最大天数 */
    private static final int MAX_ADVANCE_DAYS = 30;

    private final SessionMapper sessionMapper;
    private final SessionTemplateMapper templateMapper;
    private final ActivityMapper activityMapper;
    private final VenueMapper venueMapper;

    /* ==================== C 端：场次日历 ==================== */

    /**
     * 项目详情页的 37 格日历（今天-2 ~ 今天+34）。
     *
     * <p>规则见 {@link CalendarDayVO}：前天/昨天可看不可订；今天起 14 天可订；
     * 之后 7 天只给开售时间；最后 14 天只给日期。</p>
     */
    public List<CalendarDayVO> calendarDays(Long activityId) {
        Activity activity = activityMapper.selectById(activityId);
        if (activity == null) {
            throw new BizException(ResultCode.ACTIVITY_NOT_FOUND);
        }
        LocalDate today = LocalDate.now();
        LocalDate first = today.minusDays(CommonConstants.CALENDAR_PAST_DAYS);
        LocalDate last = today.plusDays(CommonConstants.CALENDAR_FUTURE_DAYS - 1L);

        List<Session> sessions = sessionMapper.listByActivityAndDateRange(activityId, first, last);
        Map<LocalDate, List<Session>> byDate = new LinkedHashMap<>();
        for (Session s : sessions) {
            byDate.computeIfAbsent(s.getSessionDate(), k -> new ArrayList<>()).add(s);
        }

        List<CalendarDayVO> days = new ArrayList<>(CommonConstants.CALENDAR_TOTAL_DAYS);
        LocalDate onSaleEnd = today.plusDays(CommonConstants.BOOKING_WINDOW_DAYS - 1L);
        LocalDate comingEnd = onSaleEnd.plusDays(CommonConstants.SALE_REMIND_DAYS);
        for (LocalDate d = first; !d.isAfter(last); d = d.plusDays(1)) {
            List<Session> daySessions = byDate.getOrDefault(d, Collections.emptyList());
            daySessions.sort(Comparator.comparing(Session::getStartTime));

            String dayType;
            if (d.isBefore(today)) {
                dayType = CalendarDayVO.DAY_PAST;
            } else if (!d.isAfter(onSaleEnd)) {
                dayType = CalendarDayVO.DAY_ONSALE;
            } else if (!d.isAfter(comingEnd)) {
                dayType = CalendarDayVO.DAY_COMING_SOON;
            } else {
                dayType = CalendarDayVO.DAY_UNKNOWN;
            }

            CalendarDayVO vo = CalendarDayVO.builder()
                    .date(d)
                    .dayType(dayType)
                    .dateLabel(dayLabel(d, today))
                    .weekday(weekdayLabel(d))
                    .sessionCount(0)
                    .bookable(Boolean.FALSE)
                    .onSale(Boolean.TRUE)
                    .build();

            if (CalendarDayVO.DAY_PAST.equals(dayType)) {
                List<SessionVO> vos = new ArrayList<>();
                for (Session s : daySessions) {
                    SessionVO sv = toVO(s, today);
                    sv.setBookable(Boolean.FALSE);
                    vos.add(sv);
                }
                vo.setSessions(vos);
                vo.setSessionCount(vos.size());
                vo.setPriceFrom(minPrice(vos));
                vo.setRemainingSeats(sumRemaining(vos));
            } else if (CalendarDayVO.DAY_ONSALE.equals(dayType)) {
                List<SessionVO> vos = new ArrayList<>();
                for (Session s : daySessions) {
                    vos.add(toVO(s, today));
                }
                vo.setSessions(vos);
                vo.setSessionCount(vos.size());
                vo.setPriceFrom(minPrice(vos));
                vo.setRemainingSeats(sumRemaining(vos));
                vo.setBookable(vos.stream().anyMatch(sv -> Boolean.TRUE.equals(sv.getBookable())));
            } else if (CalendarDayVO.DAY_COMING_SOON.equals(dayType)) {
                // 该日期开始可下订 = 日期 - (可订窗口-1) 的 0 点
                vo.setOpenTime(d.minusDays(CommonConstants.BOOKING_WINDOW_DAYS - 1L).atStartOfDay());
                vo.setOnSale(Boolean.FALSE);
                vo.setSessions(Collections.emptyList());
            } else {
                vo.setOnSale(Boolean.FALSE);
                vo.setSessions(Collections.emptyList());
            }
            days.add(vo);
        }
        return days;
    }

    private BigDecimal minPrice(List<SessionVO> vos) {
        return vos.stream().map(SessionVO::getPrice)
                .filter(p -> p != null)
                .min(Comparator.naturalOrder()).orElse(null);
    }

    private int sumRemaining(List<SessionVO> vos) {
        return vos.stream().mapToInt(v -> v.getRemainingSeats() == null ? 0 : v.getRemainingSeats()).sum();
    }

    private String weekdayLabel(LocalDate date) {
        return switch (date.getDayOfWeek()) {
            case MONDAY -> "周一";
            case TUESDAY -> "周二";
            case WEDNESDAY -> "周三";
            case THURSDAY -> "周四";
            case FRIDAY -> "周五";
            case SATURDAY -> "周六";
            case SUNDAY -> "周日";
        };
    }

    private String dayLabel(LocalDate date, LocalDate today) {
        if (date.equals(today)) {
            return "今天";
        }
        if (date.equals(today.plusDays(1))) {
            return "明天";
        }
        if (date.equals(today.plusDays(2))) {
            return "后天";
        }
        if (date.equals(today.minusDays(1))) {
            return "昨天";
        }
        if (date.equals(today.minusDays(2))) {
            return "前天";
        }
        return date.format(DATE_LABEL);
    }

    /**
     * 某项目未来 N 天的场次日历，按日期分组。
     *
     * @param days 查询天数，默认 14，最大 30
     */
    public Map<String, List<SessionVO>> calendar(Long activityId, Integer days) {
        Activity activity = activityMapper.selectById(activityId);
        if (activity == null) {
            throw new BizException(ResultCode.ACTIVITY_NOT_FOUND);
        }
        int span = days == null || days < 1 ? 14 : Math.min(days, MAX_ADVANCE_DAYS);
        LocalDate today = LocalDate.now();
        List<Session> sessions = sessionMapper.listByActivityAndDateRange(
                activityId, today, today.plusDays(span - 1L));

        Map<String, List<SessionVO>> grouped = new LinkedHashMap<>();
        for (Session s : sessions) {
            grouped.computeIfAbsent(s.getSessionDate().toString(), k -> new ArrayList<>())
                    .add(toVO(s, today));
        }
        // 组内按开始时间排序（SQL 已排序，这里防御性再排一次）
        grouped.values().forEach(list -> list.sort(Comparator.comparing(SessionVO::getStartTime)));
        return grouped;
    }

    /**
     * 场次详情（C 端 + 内部复用）。
     */
    public SessionVO detail(Long sessionId) {
        Session session = sessionMapper.selectById(sessionId);
        if (session == null) {
            throw new BizException(ResultCode.SESSION_NOT_FOUND);
        }
        return toVO(session, LocalDate.now());
    }

    /* ==================== 内部接口：库存 ==================== */

    /**
     * 查询场次（供 order-service 下单前校验）。
     * <p>会补全 activityTitle / venueName / durationMinutes 等展示字段，
     * 让 order-service 下单时能一次性把冗余字段写进订单，避免后续跨服务查询。</p>
     */
    public SessionDTO getSessionForOrder(Long sessionId) {
        Session session = sessionMapper.selectById(sessionId);
        if (session == null) {
            throw new BizException(ResultCode.SESSION_NOT_FOUND);
        }
        SessionDTO dto = toDTO(session);
        Activity activity = activityMapper.selectById(session.getActivityId());
        if (activity != null) {
            dto.setActivityTitle(activity.getTitle());
            dto.setDurationMinutes(activity.getDurationMinutes());
        }
        // 订单表里 venue_name 是 NOT NULL 的快照字段，这里必须补上，
        // 否则下单插入会直接报 Field 'venue_name' doesn't have a default value
        Venue venue = venueMapper.selectById(session.getVenueId());
        if (venue != null) {
            dto.setVenueName(venue.getVenueName());
        }
        return dto;
    }

    /**
     * 扣减库存 —— <b>下单流程的第一步，也是最关键的一步</b>。
     *
     * <p>执行顺序刻意安排为「先扣库存，再落订单」：库存是最稀缺的资源，
     * 先抢占再建单，失败时靠事务回滚归还。反过来（先建单再扣库存）会让
     * 用户看到「订单已创建但名额不足」的中间态。</p>
     *
     * @return true 扣减成功；false 名额不足
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deductStock(StockChangeDTO request) {
        if (request == null || request.getSessionId() == null) {
            throw new BizException(ResultCode.PARAM_ERROR, "场次 ID 不能为空");
        }
        int count = request.getCount() == null ? 0 : request.getCount();
        if (count <= 0) {
            throw new BizException(ResultCode.PARAM_ERROR, "扣减数量必须大于 0");
        }

        Session session = sessionMapper.selectById(request.getSessionId());
        if (session == null) {
            throw new BizException(ResultCode.SESSION_NOT_FOUND);
        }
        if (session.getStatus() != null && session.getStatus() == 3) {
            throw new BizException(ResultCode.SESSION_CLOSED);
        }

        // 核心：一条 SQL 完成「判断 + 扣减」，并发安全
        int affected = sessionMapper.deductSeats(request.getSessionId(), count);
        if (affected == 0) {
            log.warn("库存扣减失败（名额不足）sessionId={} count={} orderNo={}",
                    request.getSessionId(), count, request.getOrderNo());
            return false;
        }
        log.info("库存扣减成功 sessionId={} count={} orderNo={}",
                request.getSessionId(), count, request.getOrderNo());
        return true;
    }

    /**
     * 归还库存（订单取消 / 超时 / 退款）。
     * <p>幂等性由调用方（order-service 状态机）保证：同一订单只会回滚一次。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean rollbackStock(StockChangeDTO request) {
        if (request == null || request.getSessionId() == null) {
            throw new BizException(ResultCode.PARAM_ERROR, "场次 ID 不能为空");
        }
        int count = request.getCount() == null ? 0 : request.getCount();
        if (count <= 0) {
            throw new BizException(ResultCode.PARAM_ERROR, "回滚数量必须大于 0");
        }
        int affected = sessionMapper.restoreSeats(request.getSessionId(), count);
        if (affected == 0) {
            log.warn("库存归还未生效（可能已超总量或场次不存在）sessionId={} count={} orderNo={}",
                    request.getSessionId(), count, request.getOrderNo());
        } else {
            log.info("库存归还成功 sessionId={} count={} orderNo={}",
                    request.getSessionId(), count, request.getOrderNo());
        }
        return affected > 0;
    }

    /**
     * 核销后累加统计。
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean increaseVerifyStat(Long sessionId, Integer count) {
        int n = count == null ? 1 : count;
        return sessionMapper.increaseVerifiedSeats(sessionId, n) > 0;
    }

    public List<SessionDTO> listSessions(List<Long> sessionIds) {
        if (sessionIds == null || sessionIds.isEmpty()) {
            return List.of();
        }
        return sessionMapper.selectBatchIds(sessionIds).stream()
                .map(this::toDTO).collect(Collectors.toList());
    }

    /* ==================== B 端：排期管理 ==================== */

    /**
     * 商家手工新增 / 修改场次。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long save(SessionSaveDTO dto) {
        Activity activity = activityMapper.selectById(dto.getActivityId());
        if (activity == null) {
            throw new BizException(ResultCode.ACTIVITY_NOT_FOUND);
        }
        if (!dto.getEndTime().isAfter(dto.getStartTime())) {
            throw new BizException(ResultCode.PARAM_ERROR, "结束时间必须晚于开始时间");
        }
        if (dto.getSessionDate().isBefore(LocalDate.now())) {
            throw new BizException(ResultCode.PARAM_ERROR, "不能创建过去日期的场次");
        }
        // 今天的场次若开始时间已过，创建出来就是过期场次，直接拒绝；下一条留 1 分钟余量避免整点边界抖动
        if (dto.getSessionDate().equals(LocalDate.now())
                && !dto.getStartTime().isAfter(LocalTime.now())) {
            throw new BizException(ResultCode.PARAM_ERROR, "不能创建开始时间已过的场次");
        }

        Session session = new Session();
        BeanUtils.copyProperties(dto, session);
        session.setVenueId(activity.getVenueId());
        session.setMinGroupSize(dto.getMinGroupSize() == null ? activity.getMinGroupSize() : dto.getMinGroupSize());

        if (dto.getId() == null) {
            // 唯一索引 uk_activity_date_start 兜底，但先查一次给出友好提示
            if (sessionMapper.countDuplicated(dto.getActivityId(), dto.getSessionDate(), dto.getStartTime()) > 0) {
                throw new BizException(ResultCode.SESSION_DUPLICATED);
            }
            session.setRemainingSeats(dto.getTotalSeats());
            session.setBookedSeats(0);
            session.setVerifiedSeats(0);
            session.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
            sessionMapper.insert(session);
            log.info("新增场次 id={} activityId={} date={} start={}",
                    session.getId(), dto.getActivityId(), dto.getSessionDate(), dto.getStartTime());
            return session.getId();
        }

        Session exists = sessionMapper.selectById(dto.getId());
        if (exists == null) {
            throw new BizException(ResultCode.SESSION_NOT_FOUND);
        }
        // 总名额变更时同步调整剩余名额，保证「剩余 = 总量 - 已售」
        int sold = (exists.getTotalSeats() == null ? 0 : exists.getTotalSeats())
                - (exists.getRemainingSeats() == null ? 0 : exists.getRemainingSeats());
        if (dto.getTotalSeats() < sold) {
            throw new BizException(ResultCode.PARAM_ERROR,
                    "总名额不能小于已售出的 " + sold + " 个名额");
        }
        session.setRemainingSeats(dto.getTotalSeats() - sold);
        session.setBookedSeats(null);
        session.setVerifiedSeats(null);
        sessionMapper.updateById(session);
        return session.getId();
    }

    /**
     * 关闭场次。
     * <p>已有人预约的场次不允许直接关闭——否则用户手持核销码却无处可去。
     * 正确做法是先让商家处理这些订单（退款），再关。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public void close(Long sessionId) {
        Session session = sessionMapper.selectById(sessionId);
        if (session == null) {
            throw new BizException(ResultCode.SESSION_NOT_FOUND);
        }
        int total = session.getTotalSeats() == null ? 0 : session.getTotalSeats();
        int remaining = session.getRemainingSeats() == null ? 0 : session.getRemainingSeats();
        if (total > remaining) {
            throw new BizException(ResultCode.DATA_CONFLICT,
                    "该场次已有 " + (total - remaining) + " 个名额被预约，请先处理相关订单");
        }
        Session update = new Session();
        update.setId(sessionId);
        update.setStatus(3);
        sessionMapper.updateById(update);
    }

    /**
     * 商家查看某项目的场次列表（含已满、已结束，便于运营查看）。
     */
    public List<SessionVO> listForMerchant(Long activityId, LocalDate from, Integer days) {
        LocalDate start = from == null ? LocalDate.now().minusDays(1) : from;
        int span = days == null || days < 1 ? 30 : Math.min(days, 90);
        return sessionMapper.listByActivityAndDateRange(activityId, start, start.plusDays(span - 1L))
                .stream().map(s -> toVO(s, LocalDate.now())).collect(Collectors.toList());
    }

    /* ==================== 周模板批量生成 ==================== */

    /**
     * 按周模板批量生成未来 N 天的场次。
     *
     * <p>这是商家最常用的功能：与其每天手工排 20 个场次，
     * 不如配「每周二/四 19:00-21:00，8 个名额」的模板，一键生成一个月。</p>
     *
     * <p>生成的场次若与已有场次冲突（唯一索引），跳过该条而不中断整批，
     * 因为重复生成是常见的操作场景（商家点两次按钮）。</p>
     *
     * @return 实际生成的场次数
     */
    @Transactional(rollbackFor = Exception.class)
    public int generateFromTemplate(Long activityId, LocalDate fromDate, Integer days) {
        Activity activity = activityMapper.selectById(activityId);
        if (activity == null) {
            throw new BizException(ResultCode.ACTIVITY_NOT_FOUND);
        }
        List<SessionTemplate> templates = templateMapper.selectList(
                new LambdaQueryWrapper<SessionTemplate>()
                        .eq(SessionTemplate::getActivityId, activityId)
                        .eq(SessionTemplate::getStatus, 1));
        if (templates.isEmpty()) {
            throw new BizException(ResultCode.FAIL, "该项目尚未配置周模板，请先添加模板");
        }

        LocalDate start = fromDate == null ? LocalDate.now() : fromDate;
        int span = days == null || days < 1 ? 30 : Math.min(days, MAX_ADVANCE_DAYS);
        int created = 0;

        for (int i = 0; i < span; i++) {
            LocalDate date = start.plusDays(i);
            int dow = date.getDayOfWeek().getValue(); // 1=周一 ... 7=周日

            for (SessionTemplate tpl : templates) {
                if (tpl.getDayOfWeek() == null || tpl.getDayOfWeek() != dow) {
                    continue;
                }
                // 今天的开始时间已过就跳过，避免生成创建即过期的场次
                if (date.equals(LocalDate.now())
                        && (tpl.getStartTime() == null || !tpl.getStartTime().isAfter(LocalTime.now()))) {
                    continue;
                }
                if (sessionMapper.countDuplicated(activityId, date, tpl.getStartTime()) > 0) {
                    continue;
                }
                Session session = new Session();
                session.setActivityId(activityId);
                session.setVenueId(activity.getVenueId());
                session.setSessionDate(date);
                session.setStartTime(tpl.getStartTime());
                session.setEndTime(tpl.getEndTime());
                session.setTotalSeats(tpl.getTotalSeats());
                session.setRemainingSeats(tpl.getTotalSeats());
                session.setPrice(tpl.getPrice());
                session.setMinGroupSize(tpl.getMinGroupSize());
                session.setBookedSeats(0);
                session.setVerifiedSeats(0);
                session.setStatus(1);
                session.setRemark("模板生成");
                try {
                    sessionMapper.insert(session);
                    created++;
                } catch (org.springframework.dao.DuplicateKeyException e) {
                    // 并发下唯一索引兜底，跳过
                    log.debug("模板生成跳过重复场次 activityId={} date={} start={}",
                            activityId, date, tpl.getStartTime());
                }
            }
        }
        log.info("模板生成场次完成 activityId={} 天数={} 生成={}", activityId, span, created);
        return created;
    }

    /* ==================== 定时任务支撑 ==================== */

    /**
     * 把已开场的场次置为「已结束」。由定时任务每分钟调用。
     */
    @Transactional(rollbackFor = Exception.class)
    public int finishExpiredSessions() {
        int n = sessionMapper.finishExpired(LocalDateTime.now());
        if (n > 0) {
            log.info("已将 {} 个已开场场次置为已结束", n);
        }
        return n;
    }

    /* ==================== 转换 ==================== */

    private SessionDTO toDTO(Session s) {
        return SessionDTO.builder()
                .id(s.getId())
                .activityId(s.getActivityId())
                .venueId(s.getVenueId())
                .sessionDate(s.getSessionDate())
                .startTime(s.getStartTime())
                .endTime(s.getEndTime())
                .totalSeats(s.getTotalSeats())
                .remainingSeats(s.getRemainingSeats())
                .price(s.getPrice())
                .status(s.getStatus())
                .minGroupSize(s.getMinGroupSize())
                .startDateTime(s.startDateTime())
                .build();
    }

    private SessionVO toVO(Session s, LocalDate today) {
        int total = s.getTotalSeats() == null ? 0 : s.getTotalSeats();
        int remaining = s.getRemainingSeats() == null ? 0 : s.getRemainingSeats();
        boolean bookable = s.bookable(CUTOFF_MINUTES);

        return SessionVO.builder()
                .id(s.getId())
                .activityId(s.getActivityId())
                .venueId(s.getVenueId())
                .sessionDate(s.getSessionDate())
                .startTime(s.getStartTime())
                .endTime(s.getEndTime())
                .totalSeats(total)
                .remainingSeats(remaining)
                .soldSeats(total - remaining)
                .price(s.getPrice())
                .minGroupSize(s.getMinGroupSize())
                .status(s.getStatus())
                .statusText(statusText(s.getStatus()))
                .bookable(bookable)
                .label(buildLabel(s, remaining))
                .dateLabel(dateLabel(s.getSessionDate(), today))
                .build();
    }

    private String statusText(Integer status) {
        if (status == null) {
            return "未知";
        }
        return switch (status) {
            case 1 -> "可预约";
            case 2 -> "已约满";
            case 3 -> "已停止";
            case 4 -> "已结束";
            default -> "未知";
        };
    }

    private String buildLabel(Session s, int remaining) {
        String range = s.getStartTime().format(HH_MM) + "-" + s.getEndTime().format(HH_MM);
        if (s.getStatus() != null && s.getStatus() == 2) {
            return range + " 已约满";
        }
        if (remaining <= 0) {
            return range + " 已约满";
        }
        if (remaining <= 3) {
            return range + " 仅剩 " + remaining + " 位";
        }
        return range + " 剩 " + remaining + " 位";
    }

    private String dateLabel(LocalDate date, LocalDate today) {
        if (date == null) {
            return "";
        }
        if (date.equals(today)) {
            return "今天";
        }
        if (date.equals(today.plusDays(1))) {
            return "明天";
        }
        if (date.equals(today.plusDays(2))) {
            return "后天";
        }
        return date.format(DATE_LABEL);
    }

    /**
     * 供排期校验：给定时间是否在允许预约的窗口内。
     */
    public void assertBookable(Session session) {
        if (!session.bookable(CUTOFF_MINUTES)) {
            LocalDateTime start = session.startDateTime();
            if (start == null) {
                throw new BizException(ResultCode.SESSION_NOT_FOUND);
            }
            if (session.getStatus() != null && session.getStatus() == 2) {
                throw new BizException(ResultCode.SESSION_FULL);
            }
            if (session.getStatus() != null && session.getStatus() == 3) {
                throw new BizException(ResultCode.SESSION_CLOSED);
            }
            if (!LocalDateTime.now().plusMinutes(CUTOFF_MINUTES).isBefore(start)) {
                throw new BizException(ResultCode.SESSION_EXPIRED,
                        "该场次将于 " + CUTOFF_MINUTES + " 分钟内开始，已停止预约");
            }
            throw new BizException(ResultCode.SESSION_FULL);
        }
        if (session.getSessionDate() != null
                && session.getSessionDate().isAfter(LocalDate.now().plusDays(MAX_ADVANCE_DAYS))) {
            throw new BizException(ResultCode.PARAM_ERROR,
                    "仅支持预约 " + MAX_ADVANCE_DAYS + " 天内的场次");
        }
    }

    /** 供 controller 使用的模板 CRUD */
    public List<SessionTemplate> listTemplates(Long activityId) {
        return templateMapper.selectList(new LambdaQueryWrapper<SessionTemplate>()
                .eq(SessionTemplate::getActivityId, activityId)
                .orderByAsc(SessionTemplate::getDayOfWeek)
                .orderByAsc(SessionTemplate::getStartTime));
    }

    @Transactional(rollbackFor = Exception.class)
    public Long saveTemplate(SessionTemplateSaveDTO dto) {
        Activity activity = activityMapper.selectById(dto.getActivityId());
        if (activity == null) {
            throw new BizException(ResultCode.ACTIVITY_NOT_FOUND);
        }
        if (!dto.getEndTime().isAfter(dto.getStartTime())) {
            throw new BizException(ResultCode.PARAM_ERROR, "结束时间必须晚于开始时间");
        }
        SessionTemplate tpl = new SessionTemplate();
        BeanUtils.copyProperties(dto, tpl);
        tpl.setVenueId(activity.getVenueId());
        if (dto.getId() == null) {
            tpl.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
            templateMapper.insert(tpl);
            return tpl.getId();
        }
        templateMapper.updateById(tpl);
        return tpl.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteTemplate(Long templateId) {
        templateMapper.deleteById(templateId);
    }

    /** 分页查询场次（B 端订单核销选择场次时使用） */
    public Page<Session> pageByActivity(Long activityId, long pageNum, long pageSize) {
        return sessionMapper.selectPage(new Page<>(pageNum, pageSize),
                new LambdaQueryWrapper<Session>()
                        .eq(Session::getActivityId, activityId)
                        .ge(Session::getSessionDate, LocalDate.now().minusDays(7))
                        .orderByAsc(Session::getSessionDate)
                        .orderByAsc(Session::getStartTime));
    }
}
