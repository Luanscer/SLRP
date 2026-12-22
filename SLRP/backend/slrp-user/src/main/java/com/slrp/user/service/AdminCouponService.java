package com.slrp.user.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.slrp.api.client.VenueClient;
import com.slrp.common.exception.BizException;
import com.slrp.common.result.PageResult;
import com.slrp.common.result.Result;
import com.slrp.common.result.ResultCode;
import com.slrp.user.dto.AdminCouponVO;
import com.slrp.user.dto.CouponSaveDTO;
import com.slrp.user.entity.Coupon;
import com.slrp.user.mapper.CouponMapper;
import com.slrp.user.mapper.UserCouponMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 管理端优惠券模板业务：分页查询、新增 / 修改、停用启用、删除，以及领取 / 核销统计。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminCouponService {

    private final CouponMapper couponMapper;
    private final UserCouponMapper userCouponMapper;
    private final VenueClient venueClient;

    /**
     * 模板分页。keyword 匹配券名称，status 可选。
     */
    public PageResult<AdminCouponVO> page(long pageNum, long pageSize, String keyword, Integer status) {
        LambdaQueryWrapper<Coupon> wrapper = new LambdaQueryWrapper<Coupon>()
                .like(keyword != null && !keyword.isBlank(), Coupon::getTitle, keyword)
                .eq(status != null, Coupon::getStatus, status)
                .orderByDesc(Coupon::getId);
        Page<Coupon> page = couponMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);

        List<Coupon> records = page.getRecords();
        if (records.isEmpty()) {
            return PageResult.of(page.getCurrent(), page.getSize(), page.getTotal(), List.of());
        }

        Map<Long, String> venueNames = venueNames(records);
        List<AdminCouponVO> vos = new ArrayList<>(records.size());
        for (Coupon c : records) {
            AdminCouponVO vo = new AdminCouponVO();
            BeanUtils.copyProperties(c, vo);
            vo.setLimitVenueName(c.getLimitVenueId() == null ? null : venueNames.get(c.getLimitVenueId()));
            vo.setReceivedCount(userCouponMapper.countByCouponId(c.getId()));
            vo.setUsedCount(userCouponMapper.countUsedByCouponId(c.getId()));
            vos.add(vo);
        }
        return PageResult.of(page.getCurrent(), page.getSize(), page.getTotal(), vos);
    }

    /**
     * 券模板详情。
     */
    public AdminCouponVO detail(Long id) {
        Coupon c = couponMapper.selectById(id);
        if (c == null) {
            throw new BizException(ResultCode.PARAM_ERROR, "优惠券不存在");
        }
        AdminCouponVO vo = new AdminCouponVO();
        BeanUtils.copyProperties(c, vo);
        if (c.getLimitVenueId() != null) {
            vo.setLimitVenueName(venueNames(List.of(c)).get(c.getLimitVenueId()));
        }
        vo.setReceivedCount(userCouponMapper.countByCouponId(c.getId()));
        vo.setUsedCount(userCouponMapper.countUsedByCouponId(c.getId()));
        return vo;
    }

    /**
     * 新增 / 修改券模板。
     * <p>修改时有几处约束：</p>
     * <ul>
     *   <li>发行总量不能小于已领取张数，否则已发的券就"超发"了；</li>
     *   <li>当前剩余数量随总量重算：remaining = totalCount - 已领取数；</li>
     *   <li>优惠券规则（类型、门槛、面额 / 折扣）一旦有用户领取就不允许再改，避免同一张券前后规则不一致。</li>
     * </ul>
     */
    @Transactional(rollbackFor = Exception.class)
    public Long save(CouponSaveDTO dto) {
        validate(dto);
        Coupon existing = dto.getId() == null ? null : couponMapper.selectById(dto.getId());
        // 传了 id 却查不到（已被删除/从未存在）不能当新建静默插入一张新券，否则管理员会误以为改的是原券。
        if (dto.getId() != null && existing == null) {
            throw new BizException(ResultCode.PARAM_ERROR, "优惠券不存在，请刷新后重试");
        }

        if (existing == null) {
            Coupon coupon = new Coupon();
            BeanUtils.copyProperties(dto, coupon);
            coupon.setId(null);
            if (coupon.getTotalCount() == null) {
                coupon.setTotalCount(0);
            }
            // totalCount = 0 表示不限量，剩余数量记 0
            coupon.setRemainCount(coupon.getTotalCount() > 0 ? coupon.getTotalCount() : 0);
            if (coupon.getLimitPerUser() == null) {
                coupon.setLimitPerUser(1);
            }
            if (coupon.getStatus() == null) {
                coupon.setStatus(1);
            }
            couponMapper.insert(coupon);
            return coupon.getId();
        }

        long received = userCouponMapper.countByCouponId(existing.getId());
        boolean ruleChanged = !Objects.equals(existing.getType(), dto.getType())
                || !sameAmount(existing.getThreshold(), dto.getThreshold())
                || !sameAmount(existing.getValue(), dto.getValue());
        if (ruleChanged && received > 0) {
            throw new BizException(ResultCode.DATA_CONFLICT,
                    "该券已有 " + received + " 人领取，领取后不能修改券类型、门槛或面额/折扣，可新建一张券");
        }
        if (!Objects.equals(existing.getLimitVenueId(), dto.getLimitVenueId()) && received > 0) {
            throw new BizException(ResultCode.DATA_CONFLICT,
                    "该券已有 " + received + " 人领取，不能修改限定门店");
        }
        int total = dto.getTotalCount() == null ? 0 : dto.getTotalCount();
        if (total > 0 && total < received) {
            throw new BizException(ResultCode.DATA_CONFLICT,
                    "已领取 " + received + " 张，发行总量不能小于已领取数");
        }

        Coupon coupon = new Coupon();
        BeanUtils.copyProperties(dto, coupon);
        coupon.setId(existing.getId());
        coupon.setRemainCount(total > 0 ? (int) Math.max(0, total - received) : 0);
        if (coupon.getLimitPerUser() == null) {
            coupon.setLimitPerUser(existing.getLimitPerUser());
        }
        if (coupon.getStatus() == null) {
            coupon.setStatus(existing.getStatus());
        }
        couponMapper.updateById(coupon);
        return coupon.getId();
    }

    /**
     * 停用 / 启用券模板。停用后 C 端领券列表不再展示，已领取的券仍可正常使用。
     */
    public void changeStatus(Long id, Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BizException(ResultCode.PARAM_ERROR, "状态只能是 0 停用或 1 启用");
        }
        Coupon coupon = couponMapper.selectById(id);
        if (coupon == null) {
            throw new BizException(ResultCode.PARAM_ERROR, "优惠券不存在");
        }
        Coupon update = new Coupon();
        update.setId(id);
        update.setStatus(status);
        couponMapper.updateById(update);
    }

    /**
     * 删除（逻辑删除）券模板。
     * <p>已经有用户领取的券不允许删除：用户券包里引用的模板一旦消失，券的规则、门槛都查不到了。
     * 这种情况应改为停用。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        Coupon coupon = couponMapper.selectById(id);
        if (coupon == null) {
            throw new BizException(ResultCode.PARAM_ERROR, "优惠券不存在");
        }
        long received = userCouponMapper.countByCouponId(id);
        if (received > 0) {
            throw new BizException(ResultCode.DATA_CONFLICT,
                    "该券已有 " + received + " 人领取，不能删除，可改为停用");
        }
        couponMapper.deleteById(id);
    }

    /* ==================== 内部方法 ==================== */

    private void validate(CouponSaveDTO dto) {
        if (dto.getTitle() == null || dto.getTitle().isBlank()) {
            throw new BizException(ResultCode.PARAM_ERROR, "券名称不能为空");
        }
        if (dto.getTitle().length() > 100) {
            throw new BizException(ResultCode.PARAM_ERROR, "券名称最多 100 个字");
        }
        if (dto.getType() == null || (dto.getType() != 1 && dto.getType() != 2)) {
            throw new BizException(ResultCode.PARAM_ERROR, "券类型只能是 1 满减 或 2 折扣");
        }
        if (dto.getThreshold() == null) {
            dto.setThreshold(BigDecimal.ZERO);
        }
        if (dto.getThreshold().compareTo(BigDecimal.ZERO) < 0) {
            throw new BizException(ResultCode.PARAM_ERROR, "使用门槛不能为负数");
        }
        if (dto.getValue() == null || dto.getValue().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BizException(ResultCode.PARAM_ERROR, "面额 / 折扣不能为空且必须大于 0");
        }
        if (dto.getType() == 1 && dto.getThreshold().compareTo(BigDecimal.ZERO) > 0
                && dto.getValue().compareTo(dto.getThreshold()) > 0) {
            throw new BizException(ResultCode.PARAM_ERROR, "满减面额不能大于使用门槛");
        }
        if (dto.getType() == 2 && dto.getValue().compareTo(BigDecimal.ONE) >= 0) {
            throw new BizException(ResultCode.PARAM_ERROR, "折扣率需小于 1，例如 0.85 表示 8.5 折");
        }
        if (dto.getTotalCount() != null && dto.getTotalCount() < 0) {
            throw new BizException(ResultCode.PARAM_ERROR, "发行总量不能为负数");
        }
        if (dto.getLimitPerUser() != null && dto.getLimitPerUser() < 1) {
            throw new BizException(ResultCode.PARAM_ERROR, "每人限领至少 1 张");
        }
        if (dto.getStartTime() == null || dto.getEndTime() == null) {
            throw new BizException(ResultCode.PARAM_ERROR, "请设置生效和失效时间");
        }
        if (!dto.getStartTime().isBefore(dto.getEndTime())) {
            throw new BizException(ResultCode.PARAM_ERROR, "失效时间必须晚于生效时间");
        }
        if (dto.getEndTime().isBefore(LocalDateTime.now())) {
            throw new BizException(ResultCode.PARAM_ERROR, "失效时间不能早于当前时间");
        }
        if (dto.getStatus() != null && dto.getStatus() != 0 && dto.getStatus() != 1) {
            throw new BizException(ResultCode.PARAM_ERROR, "状态只能是 0 停用或 1 启用");
        }
    }

    private boolean sameAmount(BigDecimal a, BigDecimal b) {
        if (a == null && b == null) {
            return true;
        }
        if (a == null || b == null) {
            return false;
        }
        return a.compareTo(b) == 0;
    }

    private Map<Long, String> venueNames(List<Coupon> coupons) {
        Set<Long> ids = coupons.stream().map(Coupon::getLimitVenueId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, String> names = new HashMap<>();
        if (ids.isEmpty()) {
            return names;
        }
        try {
            Result<Map<Long, String>> res = venueClient.venueNames(new ArrayList<>(ids));
            if (res != null && res.isSuccess() && res.getData() != null) {
                names.putAll(res.getData());
            }
        } catch (Exception e) {
            log.warn("查询门店名称失败，券列表将不展示限定门店名称: {}", e.getMessage());
        }
        return names;
    }
}
