package com.slrp.user.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.slrp.api.dto.UserDTO;
import com.slrp.common.constant.CommonConstants;
import com.slrp.common.exception.BizException;
import com.slrp.common.result.ResultCode;
import com.slrp.user.config.UserProperties;
import com.slrp.user.dto.LoginDTO;
import com.slrp.user.dto.LoginVO;
import com.slrp.user.dto.RegisterDTO;
import com.slrp.user.dto.UpdateProfileDTO;
import com.slrp.user.entity.Member;
import com.slrp.user.entity.User;
import com.slrp.user.mapper.MemberMapper;
import com.slrp.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 用户业务：注册、登录、资料、会员成长。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserService {

    private final UserMapper userMapper;
    private final MemberMapper memberMapper;
    private final SmsService smsService;
    private final TokenService tokenService;
    private final LoginGuard loginGuard;
    private final BCryptPasswordEncoder passwordEncoder;
    private final UserProperties properties;

    private static final String SCENE_REGISTER = "register";
    private static final String SCENE_LOGIN = "login";
    private static final String LOGIN_TYPE_SMS = "sms";

    /* ==================== 注册 ==================== */

    @Transactional(rollbackFor = Exception.class)
    public LoginVO register(RegisterDTO dto) {
        smsService.verifyCode(dto.getPhone(), SCENE_REGISTER, dto.getCode());

        Long exists = userMapper.selectCount(new LambdaQueryWrapper<User>()
                .eq(User::getPhone, dto.getPhone()));
        if (exists != null && exists > 0) {
            throw new BizException(ResultCode.USER_ALREADY_EXISTS);
        }

        User user = new User();
        user.setPhone(dto.getPhone());
        user.setPassword(passwordEncoder.encode(dto.getPassword()));
        user.setUsername(dto.getUsername());
        user.setRole(CommonConstants.ROLE_USER);
        user.setStatus(CommonConstants.STATUS_ENABLED);
        user.setGender(0);
        user.setLastLogin(LocalDateTime.now());
        userMapper.insert(user);

        Member member = newMember(user.getId());
        memberMapper.insert(member);

        log.info("新用户注册成功 userId={} phone={}", user.getId(), dto.getPhone());
        return tokenService.issue(user, member);
    }

    private Member newMember(Long userId) {
        Member member = new Member();
        member.setUserId(userId);
        member.setLevel(0);
        member.setGrowth(0);
        member.setTotalConsume(BigDecimal.ZERO);
        member.setOrderCount(0);
        member.setDiscount(BigDecimal.ONE);
        return member;
    }

    /* ==================== 登录 ==================== */

    /**
     * 登录。
     * <p>失败次数限制在这里统一施加：任何一条失败路径（用户不存在、密码错、验证码错）
     * 都要计入 {@link LoginGuard}，否则攻击者只需一直撞库就能绕过阈值。
     * 用 try/catch 包住校验段，是为了让「失败计数」与「错误提示」两件事互不干扰。</p>
     */
    public LoginVO login(LoginDTO dto) {
        String phone = dto.getPhone();
        loginGuard.assertNotLocked(phone);

        User user = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getPhone, phone));
        if (user == null) {
            // 不提示「用户不存在」，统一走密码错误口径，避免枚举已注册手机号
            loginGuard.onLoginFail(phone);
            throw new BizException(ResultCode.PASSWORD_ERROR);
        }
        if (user.getStatus() == null || user.getStatus() != CommonConstants.STATUS_ENABLED) {
            throw new BizException(ResultCode.ACCOUNT_DISABLED);
        }

        if (LOGIN_TYPE_SMS.equalsIgnoreCase(dto.getLoginType())) {
            try {
                smsService.verifyCode(phone, SCENE_LOGIN, dto.getCode());
            } catch (BizException e) {
                int fails = loginGuard.onLoginFail(phone);
                // 与密码登录保持同一语义：触发锁定的那一次也要立刻告知已锁定，
                // 否则用户第 5 次看到的仍是「验证码错误」，第 6 次才发现被锁，体验割裂。
                if (fails >= loginGuard.maxLoginFail()) {
                    throw new BizException(ResultCode.LOGIN_FAIL_LOCKED,
                            "验证码错误次数过多，账号已锁定，请稍后再试");
                }
                throw e;
            }
        } else {
            if (dto.getPassword() == null || dto.getPassword().isEmpty()) {
                throw new BizException(ResultCode.PARAM_ERROR, "请输入密码");
            }
            if (!passwordEncoder.matches(dto.getPassword(), user.getPassword())) {
                int fails = loginGuard.onLoginFail(phone);
                int remain = loginGuard.maxLoginFail() - fails;
                if (remain > 0) {
                    throw new BizException(ResultCode.PASSWORD_ERROR,
                            "手机号或密码错误，还可尝试 " + remain + " 次");
                }
                throw new BizException(ResultCode.LOGIN_FAIL_LOCKED);
            }
        }

        loginGuard.onLoginSuccess(phone);
        user.setLastLogin(LocalDateTime.now());
        userMapper.updateById(user);

        Member member = memberMapper.selectOne(new LambdaQueryWrapper<Member>()
                .eq(Member::getUserId, user.getId()));
        return tokenService.issue(user, member);
    }

    /* ==================== 资料 ==================== */

    public User getById(Long id) {
        User user = userMapper.selectById(id);
        if (user == null) {
            throw new BizException(ResultCode.USER_NOT_FOUND);
        }
        return user;
    }

    public Member getMember(Long userId) {
        return memberMapper.selectOne(new LambdaQueryWrapper<Member>()
                .eq(Member::getUserId, userId));
    }

    @Transactional(rollbackFor = Exception.class)
    public User updateProfile(Long userId, UpdateProfileDTO dto) {
        User user = getById(userId);
        if (dto.getUsername() != null && !dto.getUsername().isBlank()) {
            user.setUsername(dto.getUsername());
        }
        if (dto.getAvatar() != null) {
            user.setAvatar(dto.getAvatar());
        }
        if (dto.getRealName() != null) {
            user.setRealName(dto.getRealName());
        }
        if (dto.getGender() != null) {
            user.setGender(dto.getGender());
        }
        if (dto.getBirthday() != null && !dto.getBirthday().isBlank()) {
            user.setBirthday(java.time.LocalDate.parse(dto.getBirthday()));
        }
        userMapper.updateById(user);
        return user;
    }

    /**
     * 修改密码：需校验原密码。
     */
    @Transactional(rollbackFor = Exception.class)
    public void changePassword(Long userId, String oldPassword, String newPassword) {
        User user = getById(userId);
        if (!passwordEncoder.matches(oldPassword, user.getPassword())) {
            throw new BizException(ResultCode.PASSWORD_ERROR, "原密码不正确");
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        userMapper.updateById(user);
    }

    /* ==================== 会员成长 ==================== */

    /**
     * 累计消费并升级会员。
     * <p>成长值规则：消费 1 元得 1 点成长值，按成长值划分等级；
     * 折扣率由等级决定（普通 1.00 / 银卡 0.98 / 金卡 0.95 / 黑卡 0.90）。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public void addConsume(Long userId, BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }
        Member member = memberMapper.selectOne(new LambdaQueryWrapper<Member>()
                .eq(Member::getUserId, userId));
        if (member == null) {
            member = newMember(userId);
            member.setTotalConsume(amount);
            member.setOrderCount(1);
            member.setGrowth(amount.intValue());
            applyLevel(member);
            memberMapper.insert(member);
            return;
        }
        member.setTotalConsume(member.getTotalConsume().add(amount));
        member.setOrderCount(member.getOrderCount() + 1);
        member.setGrowth(member.getGrowth() + amount.intValue());
        applyLevel(member);
        memberMapper.updateById(member);
    }

    private void applyLevel(Member member) {
        int growth = member.getGrowth() == null ? 0 : member.getGrowth();
        if (growth >= 5000) {
            member.setLevel(3);
            member.setDiscount(new BigDecimal("0.90"));
        } else if (growth >= 2000) {
            member.setLevel(2);
            member.setDiscount(new BigDecimal("0.95"));
        } else if (growth >= 500) {
            member.setLevel(1);
            member.setDiscount(new BigDecimal("0.98"));
        } else {
            member.setLevel(0);
            member.setDiscount(BigDecimal.ONE);
        }
    }

    /* ==================== 跨服务接口 ==================== */

    /**
     * 绑定商家身份：商家入驻审核通过后由 venue-service 调用。
     *
     * <p>只改 role 与 merchantId，不动密码等其他字段；已经是该商家则直接返回成功（幂等）。
     * 管理员账号不降级：若该用户本身是 ADMIN，保持 ADMIN（管理员兼商家是合法状态，
     * 但降成 MERCHANT 会让他丢掉平台管理权限）。</p>
     *
     * <p><b>注意：</b>JWT 里的 role 是签发时固化的，用户必须重新登录才能拿到 MERCHANT 令牌。
     * 无状态令牌不做服务端吊销/刷新是刻意取舍，见文档「已知行为」。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean bindMerchant(Long userId, Long merchantId) {
        if (userId == null || merchantId == null) {
            throw new BizException(ResultCode.PARAM_ERROR);
        }
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ResultCode.USER_NOT_FOUND);
        }
        if (merchantId.equals(user.getMerchantId()) && CommonConstants.ROLE_MERCHANT.equals(user.getRole())) {
            return true;
        }
        LambdaUpdateWrapper<User> update = new LambdaUpdateWrapper<User>()
                .eq(User::getId, userId)
                .set(User::getMerchantId, merchantId);
        if (!CommonConstants.ROLE_ADMIN.equals(user.getRole())) {
            update.set(User::getRole, CommonConstants.ROLE_MERCHANT);
        }
        userMapper.update(null, update);
        log.info("用户已绑定商家 userId={} merchantId={} role={}", userId, merchantId,
                CommonConstants.ROLE_ADMIN.equals(user.getRole()) ? CommonConstants.ROLE_ADMIN
                        : CommonConstants.ROLE_MERCHANT);
        return true;
    }

    public UserDTO toDTO(User user) {
        if (user == null) {
            return null;
        }
        Member member = getMember(user.getId());
        return UserDTO.builder()
                .id(user.getId())
                .username(user.getUsername())
                .phone(user.getPhone())
                .avatar(user.getAvatar())
                .role(user.getRole())
                .status(user.getStatus())
                .memberLevel(member == null ? 0 : member.getLevel())
                .discount(member == null || member.getDiscount() == null
                        ? BigDecimal.ONE : member.getDiscount())
                .totalConsume(member == null ? BigDecimal.ZERO : member.getTotalConsume())
                .createTime(user.getCreateTime())
                .build();
    }

    /**
     * 批量查询用户快照，供评论列表等场景填充昵称头像（解决 N+1）。
     */
    public Map<Long, UserDTO> mapByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Map.of();
        }
        List<User> users = userMapper.selectBatchIds(ids);
        return users.stream().collect(Collectors.toMap(User::getId, this::toDTO));
    }

    /* ==================== 管理端 ==================== */

    public com.baomidou.mybatisplus.extension.plugins.pagination.Page<User> page(
            long pageNum, long pageSize, String keyword, Integer status) {
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<User>()
                .eq(status != null, User::getStatus, status)
                .and(keyword != null && !keyword.isBlank(),
                        w -> w.like(User::getPhone, keyword).or().like(User::getUsername, keyword))
                .orderByDesc(User::getId);
        return userMapper.selectPage(new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(pageNum, pageSize), wrapper);
    }

    @Transactional(rollbackFor = Exception.class)
    public void toggleStatus(Long userId, Integer status) {
        User user = getById(userId);
        user.setStatus(status);
        userMapper.updateById(user);
    }
}
