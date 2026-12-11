package com.slrp.venue.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.slrp.common.exception.BizException;
import com.slrp.common.result.PageQuery;
import com.slrp.common.result.PageResult;
import com.slrp.common.result.ResultCode;
import com.slrp.venue.entity.Merchant;
import com.slrp.venue.mapper.MerchantMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 商家入驻服务。
 *
 * <p>流程：用户提交入驻资料 → 生成一条 audit_status=0 的商家记录 → 管理员审核 →
 * 通过后该账号才能创建门店（{@code VenueService.save} 会校验 audit_status==1）。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MerchantService {

    private final MerchantMapper merchantMapper;

    /**
     * 提交入驻申请。同一手机号只允许有一条未驳回的申请，避免重复刷单。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long apply(Merchant merchant) {
        if (merchant.getMerchantName() == null || merchant.getMerchantName().isBlank()) {
            throw new BizException(ResultCode.PARAM_ERROR, "商家名称不能为空");
        }
        if (merchant.getContactName() == null || merchant.getContactName().isBlank()) {
            throw new BizException(ResultCode.PARAM_ERROR, "联系人不能为空");
        }
        if (merchant.getContactPhone() == null || merchant.getContactPhone().isBlank()) {
            throw new BizException(ResultCode.PARAM_ERROR, "联系电话不能为空");
        }

        Long exists = merchantMapper.selectCount(new LambdaQueryWrapper<Merchant>()
                .eq(Merchant::getContactPhone, merchant.getContactPhone())
                .ne(Merchant::getAuditStatus, 2));
        if (exists != null && exists > 0) {
            throw new BizException(ResultCode.DATA_CONFLICT, "该手机号已有入驻申请，请勿重复提交");
        }

        merchant.setId(null);
        merchant.setAuditStatus(0);
        merchant.setAuditRemark(null);
        merchant.setAuditTime(null);
        merchant.setStatus(1);
        merchantMapper.insert(merchant);
        log.info("商家入驻申请已提交 id={} name={}", merchant.getId(), merchant.getMerchantName());
        return merchant.getId();
    }

    /**
     * 审核。通过时把 audit_time 落库，便于追溯。
     *
     * @param auditStatus 1 通过 2 驳回
     */
    @Transactional(rollbackFor = Exception.class)
    public void audit(Long merchantId, Integer auditStatus, String remark) {
        if (auditStatus == null || (auditStatus != 1 && auditStatus != 2)) {
            throw new BizException(ResultCode.PARAM_ERROR, "审核结果只能是通过或驳回");
        }
        Merchant merchant = merchantMapper.selectById(merchantId);
        if (merchant == null) {
            throw new BizException(ResultCode.MERCHANT_NOT_FOUND);
        }
        if (merchant.getAuditStatus() != null && merchant.getAuditStatus() == 1) {
            throw new BizException(ResultCode.DATA_CONFLICT, "该商家已通过审核");
        }
        Merchant update = new Merchant();
        update.setId(merchantId);
        update.setAuditStatus(auditStatus);
        update.setAuditRemark(remark);
        update.setAuditTime(LocalDateTime.now());
        merchantMapper.updateById(update);
        log.info("商家审核完成 id={} status={} remark={}", merchantId, auditStatus, remark);
    }

    public PageResult<Merchant> page(Integer auditStatus, PageQuery query) {
        Page<Merchant> page = merchantMapper.selectPage(
                new Page<>(query.resolvePageNum(), query.resolvePageSize()),
                new LambdaQueryWrapper<Merchant>()
                        .eq(auditStatus != null, Merchant::getAuditStatus, auditStatus)
                        .orderByAsc(Merchant::getAuditStatus)
                        .orderByDesc(Merchant::getId));
        return PageResult.of(page.getCurrent(), page.getSize(), page.getTotal(), page.getRecords());
    }

    /** 商家自行查看自己的入驻资料 */
    public Merchant getById(Long merchantId) {
        Merchant merchant = merchantMapper.selectById(merchantId);
        if (merchant == null) {
            throw new BizException(ResultCode.MERCHANT_NOT_FOUND);
        }
        return merchant;
    }
}
