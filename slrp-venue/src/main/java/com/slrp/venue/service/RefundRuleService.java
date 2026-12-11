package com.slrp.venue.service;

import com.slrp.common.exception.BizException;
import com.slrp.common.result.ResultCode;
import com.slrp.venue.entity.RefundRule;
import com.slrp.venue.mapper.RefundRuleMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 阶梯退改规则引擎。
 *
 * <p><b>设计动机</b>：退改手续费是业务规则里最容易变的部分——节假日要收紧、
 * 淡季要放宽、不同门店政策不同。如果写成 {@code if (hours > 24) fee = 0; else if ...}
 * 散落在 service 里，每次调整都要改代码、重新发版。</p>
 *
 * <p><b>做法</b>：把「区间 → 比例」配置进 {@code t_refund_rule}，
 * 运行时按实际提前小时数匹配区间。改规则只改数据。</p>
 *
 * <p><b>优先级</b>：项目级 &gt; 门店级 &gt; 平台默认。
 * 匹配时先按作用域过滤出候选集，再按 {@code min_hours_before} 降序找第一个
 * 满足 {@code min <= hours < max} 的规则。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RefundRuleService {

    private final RefundRuleMapper refundRuleMapper;

    /**
     * 规则计算结果。
     *
     * @param feeAmount  手续费金额
     * @param refundAmount 实退金额
     * @param feeRate    命中的扣费比例
     * @param ruleId     命中的规则 ID，便于审计
     * @param ruleName   规则名，写进退款单快照
     * @param hoursBefore 距开场的实际小时数
     */
    public record RefundCalc(BigDecimal feeAmount,
                             BigDecimal refundAmount,
                             BigDecimal feeRate,
                             Long ruleId,
                             String ruleName,
                             long hoursBefore) {
    }

    /**
     * 计算退款金额。
     *
     * @param activityId  项目 ID
     * @param venueId     门店 ID
     * @param payAmount   用户实付金额
     * @param sessionTime 场次开始时间
     * @param now         申请退款的时间
     * @return 计算结果
     * @throws BizException 当规则判定为不可退（feeRate = 1.00）时抛出
     */
    public RefundCalc calculate(Long activityId, Long venueId, BigDecimal payAmount,
                                LocalDateTime sessionTime, LocalDateTime now) {
        if (payAmount == null || payAmount.signum() < 0) {
            throw new BizException(ResultCode.REFUND_AMOUNT_ERROR, "退款金额异常");
        }
        if (sessionTime == null) {
            throw new BizException(ResultCode.SESSION_NOT_FOUND);
        }

        long hours = Duration.between(now, sessionTime).toHours();
        // 已开场的场次一律不可退
        if (hours < 0) {
            throw new BizException(ResultCode.REFUND_NOT_ALLOWED, "场次已开始，无法退款");
        }

        List<RefundRule> rules = refundRuleMapper.listEffective(activityId, venueId);
        if (rules.isEmpty()) {
            // 极端情况：没有任何规则配置，按「开场前 24 小时免费退」兜底，避免误伤用户
            log.warn("未配置退改规则，适用兜底策略 activityId={} venueId={}", activityId, venueId);
            BigDecimal fee = hours >= 24 ? BigDecimal.ZERO
                    : payAmount.multiply(new BigDecimal("0.30")).setScale(2, RoundingMode.HALF_UP);
            return new RefundCalc(fee, payAmount.subtract(fee),
                    hours >= 24 ? BigDecimal.ZERO : new BigDecimal("0.30"),
                    null, "默认兜底规则", hours);
        }

        // 按作用域优先级选出一组规则：项目级 > 门店级 > 平台默认
        List<RefundRule> scoped = preferScope(rules, activityId, venueId);

        for (RefundRule rule : scoped) {
            int min = rule.getMinHoursBefore() == null ? 0 : rule.getMinHoursBefore();
            int max = rule.getMaxHoursBefore() == null ? Integer.MAX_VALUE : rule.getMaxHoursBefore();
            if (hours >= min && hours < max) {
                BigDecimal rate = rule.getFeeRate() == null ? BigDecimal.ZERO : rule.getFeeRate();
                if (rate.compareTo(BigDecimal.ONE) >= 0) {
                    throw new BizException(ResultCode.REFUND_NOT_ALLOWED,
                            "距开场不足 " + max + " 小时，按规则「" + rule.getRuleName() + "」不可退款");
                }
                BigDecimal fee = payAmount.multiply(rate).setScale(2, RoundingMode.HALF_UP);
                BigDecimal refund = payAmount.subtract(fee);
                if (refund.signum() < 0) {
                    refund = BigDecimal.ZERO;
                    fee = payAmount;
                }
                log.info("退改规则命中 activityId={} hours={} rule={} rate={} fee={}",
                        activityId, hours, rule.getRuleName(), rate, fee);
                return new RefundCalc(fee, refund, rate, rule.getId(), rule.getRuleName(), hours);
            }
        }

        // 有规则但没命中任何区间：说明配置有缺口，按全额退处理（宁可让利也不误伤）
        log.warn("退改规则存在缺口 hours={} activityId={}，按全额退兜底", hours, activityId);
        return new RefundCalc(BigDecimal.ZERO, payAmount, BigDecimal.ZERO, null, "未命中区间", hours);
    }

    /**
     * 从候选规则中挑出优先级最高的一组作用域。
     * <p>SQL 已按 {@code activity_id IS NULL, venue_id IS NULL} 升序返回，
     * 即项目级在前、平台级在后，这里只需截取第一个非空作用域。</p>
     */
    private List<RefundRule> preferScope(List<RefundRule> rules, Long activityId, Long venueId) {
        List<RefundRule> activityLevel = rules.stream()
                .filter(r -> r.getActivityId() != null && r.getActivityId().equals(activityId))
                .toList();
        if (!activityLevel.isEmpty()) {
            return activityLevel;
        }
        List<RefundRule> venueLevel = rules.stream()
                .filter(r -> r.getActivityId() == null
                        && r.getVenueId() != null && r.getVenueId().equals(venueId))
                .toList();
        if (!venueLevel.isEmpty()) {
            return venueLevel;
        }
        return rules.stream()
                .filter(r -> r.getActivityId() == null && r.getVenueId() == null)
                .toList();
    }

    /* ==================== 规则维护（管理员） ==================== */

    /**
     * 按作用域查询规则，用于后台配置界面。
     * <p>不传作用域时返回平台默认规则；传了就精确匹配该作用域，
     * 避免后台把「门店 A 的规则」误显示成「门店 B 的」。</p>
     */
    public List<RefundRule> listRules(Long activityId, Long venueId) {
        return refundRuleMapper.selectList(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<RefundRule>()
                .eq(activityId != null, RefundRule::getActivityId, activityId)
                .eq(activityId == null && venueId != null, RefundRule::getVenueId, venueId)
                .isNull(activityId == null && venueId == null, RefundRule::getActivityId)
                .isNull(activityId == null && venueId == null, RefundRule::getVenueId)
                .orderByAsc(RefundRule::getMinHoursBefore));
    }

    /**
     * 新增 / 修改规则。
     * <p>区间合法性在这里统一校验，避免配置出「min &gt; max」导致所有区间都匹配不上。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public Long saveRule(RefundRule rule) {
        if (rule.getRuleName() == null || rule.getRuleName().isBlank()) {
            throw new BizException(ResultCode.PARAM_ERROR, "规则名称不能为空");
        }
        int min = rule.getMinHoursBefore() == null ? 0 : rule.getMinHoursBefore();
        int max = rule.getMaxHoursBefore() == null ? Integer.MAX_VALUE : rule.getMaxHoursBefore();
        if (min < 0 || max < 0) {
            throw new BizException(ResultCode.PARAM_ERROR, "小时数不能为负");
        }
        if (min >= max) {
            throw new BizException(ResultCode.PARAM_ERROR,
                    "区间下界(" + min + ")必须小于上界(" + max + ")");
        }
        if (rule.getFeeRate() == null || rule.getFeeRate().signum() < 0
                || rule.getFeeRate().compareTo(BigDecimal.ONE) > 0) {
            throw new BizException(ResultCode.PARAM_ERROR, "扣费比例必须在 0~1 之间");
        }
        rule.setMinHoursBefore(min);
        if (rule.getStatus() == null) {
            rule.setStatus(1);
        }
        if (rule.getId() == null) {
            refundRuleMapper.insert(rule);
        } else {
            refundRuleMapper.updateById(rule);
        }
        log.info("退改规则保存 id={} name={} 区间=[{}, {}) rate={}",
                rule.getId(), rule.getRuleName(), min, max, rule.getFeeRate());
        return rule.getId();
    }

    /**
     * 给用户展示的退改说明文案（项目详情页使用）。
     */
    public String describe(Long activityId, Long venueId) {
        List<RefundRule> rules = refundRuleMapper.listEffective(activityId, venueId);
        if (rules.isEmpty()) {
            return "开场前 24 小时可免费退款，24 小时内收取 30% 手续费";
        }
        List<RefundRule> scoped = preferScope(rules, activityId, venueId);
        StringBuilder sb = new StringBuilder();
        scoped.stream()
                .sorted((a, b) -> Integer.compare(
                        b.getMinHoursBefore() == null ? 0 : b.getMinHoursBefore(),
                        a.getMinHoursBefore() == null ? 0 : a.getMinHoursBefore()))
                .forEach(r -> {
                    BigDecimal rate = r.getFeeRate() == null ? BigDecimal.ZERO : r.getFeeRate();
                    if (sb.length() > 0) {
                        sb.append("；");
                    }
                    if (rate.signum() == 0) {
                        sb.append("开场前 ").append(r.getMinHoursBefore()).append(" 小时以上免费退");
                    } else if (rate.compareTo(BigDecimal.ONE) >= 0) {
                        sb.append("开场前 ").append(r.getMaxHoursBefore()).append(" 小时内不可退");
                    } else {
                        sb.append("开场前 ").append(r.getMinHoursBefore()).append("~")
                                .append(r.getMaxHoursBefore()).append(" 小时退，收取 ")
                                .append(rate.multiply(new BigDecimal("100")).stripTrailingZeros()
                                        .toPlainString()).append("% 手续费");
                    }
                });
        return sb.toString();
    }
}
