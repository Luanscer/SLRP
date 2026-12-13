package com.slrp.venue.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.slrp.api.client.UserClient;
import com.slrp.common.exception.BizException;
import com.slrp.common.result.PageQuery;
import com.slrp.common.result.PageResult;
import com.slrp.common.result.Result;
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
 *
 * <p><b>审核通过必须同时升级用户角色</b>：否则申请人的 t_user.role 仍是 USER，
 * 即使商家记录已通过审核，登录后也进不了商家后台（会被 {@code @RequireRole(MERCHANT)} 拦掉）。
 * 这里通过 Feign 调 user-service 的绑定接口完成升级，失败只记录告警不阻断审核——
 * 管理员不该因为用户服务抖动就无法完成审核，绑定可由定时补偿或人工重试补上。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MerchantService {

    private final MerchantMapper merchantMapper;
    private final UserClient userClient;

    /**
     * 提交入驻申请。同一手机号只允许有一条未驳回的申请，避免重复刷单。
     *
     * @param applicantUserId 提交申请的用户 ID，用于审核通过后升级角色
     */
    @Transactional(rollbackFor = Exception.class)
    public Long apply(Long applicantUserId, Merchant merchant) {
        if (applicantUserId == null) {
            throw new BizException(ResultCode.UNAUTHORIZED);
        }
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

        // 同一用户也不应该有两条在途/已通过的申请，否则审核通过时不知道绑定哪个商家
        Long mine = merchantMapper.selectCount(new LambdaQueryWrapper<Merchant>()
                .eq(Merchant::getApplicantUserId, applicantUserId)
                .ne(Merchant::getAuditStatus, 2));
        if (mine != null && mine > 0) {
            throw new BizException(ResultCode.DATA_CONFLICT, "您已提交过入驻申请，请等待审核");
        }

        merchant.setId(null);
        // 申请人身份由登录上下文决定，不采信请求体里的值
        merchant.setApplicantUserId(applicantUserId);
        merchant.setAuditStatus(0);
        merchant.setAuditRemark(null);
        merchant.setAuditTime(null);
        merchant.setStatus(1);
        merchantMapper.insert(merchant);
        log.info("商家入驻申请已提交 id={} name={} applicant={}",
                merchant.getId(), merchant.getMerchantName(), applicantUserId);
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

        // 审核通过 → 把申请人升级为商家。
        // 失败只告警不抛出：审核结果已经落库，不该因为 user-service 抖动就整体回滚，
        // 否则管理员会看到「审核失败」但库里其实已经通过了，反而更难排查。
        if (auditStatus == 1) {
            bindApplicantRole(merchant.getApplicantUserId(), merchantId);
        }
    }

    /**
     * 调 user-service 把申请人升级为商家角色。
     */
    private void bindApplicantRole(Long applicantUserId, Long merchantId) {
        if (applicantUserId == null) {
            log.warn("商家审核通过但缺少申请人 ID，无法自动升级角色 merchantId={}（可用管理接口人工处理）", merchantId);
            return;
        }
        try {
            Result<Boolean> result = userClient.bindMerchant(applicantUserId, merchantId);
            if (result != null && result.isSuccess()) {
                log.info("申请人已升级为商家 userId={} merchantId={}", applicantUserId, merchantId);
            } else {
                log.warn("申请人角色升级失败 userId={} merchantId={} msg={}", applicantUserId, merchantId,
                        result == null ? "下游无响应" : result.getMessage());
            }
        } catch (Exception e) {
            log.error("申请人角色升级异常 userId={} merchantId={}", applicantUserId, merchantId, e);
        }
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
