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
import java.util.List;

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
        if (auditStatus == 1) {
            // 先记为未绑定，绑定成功再置 1；失败时由 MerchantRoleTask 定时补偿重试
            update.setRoleBound(0);
        }
        merchantMapper.updateById(update);
        log.info("商家审核完成 id={} status={} remark={}", merchantId, auditStatus, remark);

        // 审核通过 → 把申请人升级为商家。
        // 失败不抛出：审核结果已经落库，不该因为 user-service 抖动就整体回滚，
        // 否则管理员会看到「审核失败」但库里其实已经通过了，反而更难排查。
        // 绑定失败保持 role_bound=0，由定时任务补偿重试（见 compensateRoleBindings）。
        if (auditStatus == 1) {
            if (bindApplicantRole(merchant.getApplicantUserId(), merchantId)) {
                markRoleBound(merchantId);
            }
        }
        // 站内消息：入驻审核结果通知申请人（等事务提交后发，失败只告警）
        notifyApplicant(merchant, auditStatus, remark);
    }

    /**
     * 审核结果站内消息。通知是旁路：失败只记日志，不影响审核结果。
     */
    private void notifyApplicant(Merchant merchant, Integer auditStatus, String remark) {
        Long userId = merchant.getApplicantUserId();
        if (userId == null) {
            return;
        }
        boolean approved = auditStatus == 1;
        String title = approved ? "商家入驻审核通过" : "商家入驻审核未通过";
        String content = approved
                ? "你申请的商家「" + merchant.getMerchantName() + "」已通过入驻审核，"
                        + "现在可以创建门店并发布体验项目了。"
                : "你申请的商家「" + merchant.getMerchantName() + "」未通过入驻审核"
                        + (remark == null || remark.isBlank() ? "。" : "，原因：" + remark + "。")
                        + "请修改资料后重新提交。";
        // C 端 SPA 没有 /merchant/dashboard（那是管理端 5174 的路由），
        // 链接到 C 端的入驻申请页；该页已通过状态有「进入商家后台」入口，不会点了落回首页。
        String link = approved ? "/merchant/apply" : "/mine";
        Runnable task = () -> {
            try {
                Result<Boolean> result = userClient.sendNotification(
                        userId, "SYSTEM", title, content, link, merchant.getId());
                if (result == null || !result.isSuccess()) {
                    log.warn("入驻审核站内消息发送失败 userId={} merchantId={} msg={}",
                            userId, merchant.getId(),
                            result == null ? "用户服务无响应" : result.getMessage());
                }
            } catch (Exception e) {
                log.warn("入驻审核站内消息发送异常 userId={} merchantId={}", userId, merchant.getId(), e);
            }
        };
        if (org.springframework.transaction.support.TransactionSynchronizationManager.isSynchronizationActive()) {
            org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                    new org.springframework.transaction.support.TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            task.run();
                        }
                    });
        } else {
            task.run();
        }
    }

    /**
     * 调 user-service 把申请人升级为商家角色。
     *
     * @return true 表示已绑定成功（或本来就是这个商家的商家）
     */
    private boolean bindApplicantRole(Long applicantUserId, Long merchantId) {
        if (applicantUserId == null) {
            log.warn("商家审核通过但缺少申请人 ID，无法自动升级角色 merchantId={}", merchantId);
            return false;
        }
        try {
            Result<Boolean> result = userClient.bindMerchant(applicantUserId, merchantId);
            if (result != null && result.isSuccess()) {
                log.info("申请人已升级为商家 userId={} merchantId={}", applicantUserId, merchantId);
                return true;
            }
            // 用户已被注销时 user-service 返回 USER_NOT_FOUND，不会再重试成功：
            // 直接标记已处理（role_bound=1），避免补偿任务无限重试
            if (result != null && result.getCode() == ResultCode.USER_NOT_FOUND.getCode()) {
                log.warn("申请人用户不存在（可能已注销），放弃角色绑定 merchantId={} applicantUserId={}",
                        merchantId, applicantUserId);
                markRoleBound(merchantId);
                return true;
            }
            log.warn("申请人角色升级失败 userId={} merchantId={} msg={}", applicantUserId, merchantId,
                    result == null ? "下游无响应" : result.getMessage());
            return false;
        } catch (Exception e) {
            log.error("申请人角色升级异常 userId={} merchantId={}", applicantUserId, merchantId, e);
            return false;
        }
    }

    /** 角色绑定成功（或确认无需再绑）后置位，补偿任务不再处理。 */
    private void markRoleBound(Long merchantId) {
        Merchant bound = new Merchant();
        bound.setId(merchantId);
        bound.setRoleBound(1);
        bound.setRoleBindTime(LocalDateTime.now());
        merchantMapper.updateById(bound);
    }

    /**
     * 定时补偿：扫描「审核已通过但角色绑定失败」的商家，重试绑定申请人角色。
     * <p>审核时 user-service 抖动会导致 bindApplicantRole 失败（role_bound=0），
     * 用户收到「审核通过」消息却仍是 USER 角色进不了商家后台；这里由
     * {@code MerchantRoleTask} 每分钟重试，直到成功（或用户已注销）。</p>
     *
     * @return 本次补偿成功条数
     */
    public int compensateRoleBindings() {
        List<Merchant> pending = merchantMapper.selectList(new LambdaQueryWrapper<Merchant>()
                .eq(Merchant::getAuditStatus, 1)
                .eq(Merchant::getRoleBound, 0));
        int fixed = 0;
        for (Merchant m : pending) {
            if (bindApplicantRole(m.getApplicantUserId(), m.getId())) {
                markRoleBound(m.getId());
                fixed++;
            }
        }
        if (!pending.isEmpty()) {
            log.info("商家角色绑定补偿：待处理 {} 条，本次成功 {} 条", pending.size(), fixed);
        }
        return fixed;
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

    /**
     * 按申请人查最近一条入驻申请（含待审核/已驳回）。
     * <p>申请人还没通过审核时 t_user.merchant_id 为空，不能靠 merchantId 查——
     * 否则提交完申请再刷新页面永远显示「尚未提交」。驳回后重新提交会新增一条记录，
     * 所以这里取最新一条（按 id 倒序）。</p>
     */
    public Merchant mine(Long applicantUserId) {
        if (applicantUserId == null) {
            return null;
        }
        return merchantMapper.selectOne(new LambdaQueryWrapper<Merchant>()
                .eq(Merchant::getApplicantUserId, applicantUserId)
                .orderByDesc(Merchant::getId)
                .last("LIMIT 1"));
    }
}
