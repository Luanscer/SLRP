<template>
  <div v-loading="loading" class="page">
    <h1 class="page-title">确认预约信息</h1>

    <div v-if="session && preview" class="layout">
      <div class="left">
        <!-- 场次信息 -->
        <div class="card">
          <div class="sec-title">场次信息</div>
          <div class="session-row">
            <div class="s-main">
              <div class="s-title">{{ preview.activityTitle }}</div>
              <div class="s-venue">{{ preview.venueName }} · {{ preview.venueAddress }}</div>
            </div>
            <div class="s-time">
              <div class="s-date">{{ preview.sessionDate }}</div>
              <div class="s-clock">
                {{ t(preview.startTime) }} - {{ t(preview.endTime) }}
              </div>
            </div>
          </div>
        </div>

        <!-- 人数 -->
        <div class="card">
          <div class="sec-title">预约人数</div>
          <div class="people-row">
            <el-input-number
              v-model="form.peopleCount"
              :min="1"
              :max="maxPeople"
              @change="refreshPreview"
            />
            <span class="muted">
              该场次剩余 {{ preview.remainingSeats }} 个名额，单笔最多 {{ maxPeople }} 人
            </span>
          </div>
          <el-alert
            v-if="preview.blockReason"
            :title="preview.blockReason"
            type="error"
            :closable="false"
            show-icon
            class="mt12"
          />
        </div>

        <!-- 联系人 -->
        <div class="card">
          <div class="sec-title">联系人</div>
          <el-form :model="form" label-width="80px" class="contact-form">
            <el-form-item label="姓名">
              <el-input v-model="form.contactName" placeholder="到场人姓名" maxlength="20" />
            </el-form-item>
            <el-form-item label="手机号">
              <el-input v-model="form.contactPhone" placeholder="用于接收预约通知" maxlength="11" />
            </el-form-item>
            <el-form-item label="备注">
              <el-input
                v-model="form.remark"
                type="textarea"
                :rows="2"
                maxlength="100"
                show-word-limit
                placeholder="口味、剧本偏好、忌口等（选填）"
              />
            </el-form-item>
          </el-form>
        </div>

        <!-- 优惠券 -->
        <div class="card">
          <div class="sec-title">优惠券</div>
          <div v-if="coupons.length" class="coupon-list">
            <div
              :class="['coupon', { on: !form.userCouponId }]"
              @click="pickCoupon(null)"
            >
              <span>不使用优惠券</span>
            </div>
            <div
              v-for="c in coupons"
              :key="c.userCouponId"
              :class="['coupon', { on: form.userCouponId === c.userCouponId, disabled: !couponUsable(c) }]"
              @click="pickCoupon(c)"
            >
              <div class="c-left">
                <span class="c-rule">{{ c.displayRule }}</span>
                <span class="c-title">{{ c.title }}</span>
                <span class="c-exp">{{ fmtTime(c.endTime) }} 到期</span>
              </div>
              <div class="c-right">
                <span v-if="!couponUsable(c)" class="c-tip">{{ unusableReason(c) }}</span>
                <el-icon v-else-if="form.userCouponId === c.userCouponId" class="c-check">
                  <CircleCheckFilled />
                </el-icon>
              </div>
            </div>
          </div>
          <el-empty v-else description="暂无可用优惠券" :image-size="60" />
        </div>
      </div>

      <!-- 右侧金额 -->
      <div class="right">
        <div class="card sticky">
          <div class="sec-title">价格明细</div>
          <div class="amt-row">
            <span>单价</span>
            <span>¥{{ money(preview.unitPrice) }} × {{ form.peopleCount }}</span>
          </div>
          <div class="amt-row">
            <span>原价合计</span>
            <span>¥{{ money(preview.totalAmount) }}</span>
          </div>
          <div class="amt-row" v-if="Number(preview.memberDiscountAmount) > 0">
            <span>会员折扣 <small class="muted" v-if="memberTip">{{ memberTip }}</small></span>
            <span class="minus">-¥{{ money(preview.memberDiscountAmount) }}</span>
          </div>
          <div class="amt-row" v-if="Number(preview.couponDiscountAmount) > 0">
            <span>优惠券 <small class="muted">{{ preview.couponTitle }}</small></span>
            <span class="minus">-¥{{ money(preview.couponDiscountAmount) }}</span>
          </div>
          <div class="amt-total">
            <span>应付</span>
            <span class="pay">¥{{ money(preview.payAmount) }}</span>
          </div>

          <div class="refund-tip" v-if="preview.refundRuleText">
            <el-icon><InfoFilled /></el-icon>
            <span>{{ preview.refundRuleText }}</span>
          </div>

          <el-button
            type="primary"
            size="large"
            class="submit"
            :disabled="!!preview.blockReason"
            :loading="submitting"
            @click="submit"
          >
            提交预约
          </el-button>
          <p class="agree muted">
            提交后 15 分钟内完成支付，否则订单自动取消并释放名额
          </p>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import http, { orderApi, couponApi } from '@/api'
import { useUserStore } from '@/stores/user'

const route = useRoute()
const router = useRouter()
const store = useUserStore()

const loading = ref(false)
const submitting = ref(false)
const session = ref(null)
const preview = ref(null)
const coupons = ref([])
const maxPeople = ref(20)

const form = reactive({
  sessionId: Number(route.params.sessionId),
  peopleCount: 1,
  contactName: '',
  contactPhone: '',
  userCouponId: null,
  remark: ''
})

const memberTip = computed(() => {
  const lv = store.user?.memberLevel
  const names = { 0: '普通会员', 1: '银卡会员', 2: '金卡会员', 3: '黑卡会员' }
  return lv === undefined || lv === null ? '' : names[lv] || ''
})

function money(v) {
  return Number(v ?? 0).toFixed(2)
}

function t(v) {
  return (v || '').slice(0, 5)
}

function fmtTime(v) {
  return (v || '').replace('T', ' ').slice(0, 10)
}

/** 券是否可用于当前订单：门槛按「原价合计」判断，与后端 calculateDiscount 保持一致 */
function couponUsable(c) {
  if (c.status !== 0) return false
  const total = Number(preview.value?.totalAmount ?? 0)
  if (c.threshold && total < Number(c.threshold)) return false
  if (c.limitVenueId && session.value && Number(c.limitVenueId) !== Number(session.value.venueId)) return false
  return true
}

function unusableReason(c) {
  if (c.status !== 0) return '不可用'
  return '未达门槛'
}

async function loadSession() {
  // 场次详情走 venue 服务；这里直接用底层 http 实例调，接口很少不必再包一层
  session.value = await http.get(`/venue/session/${form.sessionId}`)
}

async function refreshPreview() {
  preview.value = await orderApi.preview({
    sessionId: form.sessionId,
    peopleCount: form.peopleCount,
    userCouponId: form.userCouponId || undefined
  })
}

async function pickCoupon(c) {
  if (c && !couponUsable(c)) {
    ElMessage.warning('该券不满足使用条件')
    return
  }
  form.userCouponId = c ? c.userCouponId : null
  await refreshPreview()
}

function validate() {
  if (!form.contactName.trim()) {
    ElMessage.warning('请填写联系人姓名')
    return false
  }
  if (!/^1[3-9]\d{9}$/.test(form.contactPhone)) {
    ElMessage.warning('请填写正确的手机号')
    return false
  }
  return true
}

async function submit() {
  if (!validate()) return
  submitting.value = true
  try {
    const order = await orderApi.create({ ...form, userCouponId: form.userCouponId || null })
    ElMessage.success('预约创建成功，请尽快完成支付')
    router.replace(`/order/${order.id}`)
  } finally {
    submitting.value = false
  }
}

onMounted(async () => {
  loading.value = true
  try {
    await loadSession()
    // 用场次的活动信息补人数上限
    if (session.value) {
      maxPeople.value = Math.max(
        1,
        Math.min(20, session.value.remainingSeats || 20)
      )
    }
    await refreshPreview()
    // 默认带出用户手机号，省得每次手打
    if (store.user?.phone) form.contactPhone = store.user.phone
    if (store.user?.username) form.contactName = store.user.username
    try {
      const all = await couponApi.mine({ status: 0 })
      coupons.value = (all || []).filter((c) => c.status === 0)
    } catch (e) {
      /* 券包拉取失败不影响下单 */
    }
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.page-title {
  font-size: 22px;
  margin: 0 0 20px;
}

.layout {
  display: flex;
  gap: 20px;
  align-items: flex-start;
}

.left {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.right {
  width: 340px;
  flex-shrink: 0;
}

.sticky {
  position: sticky;
  top: 84px;
}

.sec-title {
  font-size: 15px;
  font-weight: 600;
  margin-bottom: 14px;
}

.session-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16px;
}

.s-title {
  font-size: 17px;
  font-weight: 600;
  margin-bottom: 6px;
}

.s-venue {
  font-size: 13px;
  color: var(--ink-3);
}

.s-time {
  text-align: right;
  flex-shrink: 0;
}

.s-date {
  font-size: 14px;
  font-weight: 600;
  margin-bottom: 4px;
}

.s-clock {
  font-size: 13px;
  color: var(--brand);
  font-weight: 600;
}

.people-row {
  display: flex;
  align-items: center;
  gap: 14px;
  flex-wrap: wrap;
}

.mt12 {
  margin-top: 12px;
}

.contact-form {
  max-width: 460px;
}

.coupon-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.coupon {
  display: flex;
  align-items: center;
  justify-content: space-between;
  border: 1px solid var(--line);
  border-radius: 10px;
  padding: 12px 16px;
  cursor: pointer;
  transition: all 0.15s;
}

.coupon:hover {
  border-color: var(--brand);
}

.coupon.on {
  border-color: var(--brand);
  background: #fff7f2;
}

.coupon.disabled {
  opacity: 0.55;
  cursor: not-allowed;
}

.c-left {
  display: flex;
  align-items: baseline;
  gap: 12px;
  flex-wrap: wrap;
}

.c-rule {
  color: var(--brand);
  font-weight: 700;
  font-size: 15px;
}

.c-title {
  font-size: 13px;
}

.c-exp {
  font-size: 12px;
  color: var(--ink-3);
}

.c-tip {
  font-size: 12px;
  color: var(--ink-3);
}

.c-check {
  color: var(--brand);
  font-size: 18px;
}

.amt-row {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  font-size: 13px;
  color: var(--ink-2);
  padding: 8px 0;
}

.amt-row .minus {
  color: #f5222d;
}

.amt-total {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  border-top: 1px dashed var(--line);
  margin-top: 8px;
  padding-top: 14px;
  font-size: 14px;
}

.amt-total .pay {
  color: var(--brand);
  font-size: 26px;
  font-weight: 700;
}

.refund-tip {
  display: flex;
  gap: 6px;
  margin: 14px 0;
  font-size: 12px;
  color: var(--ink-3);
  line-height: 1.6;
  background: var(--bg);
  padding: 10px 12px;
  border-radius: 8px;
}

.submit {
  width: 100%;
  margin-top: 6px;
}

.agree {
  text-align: center;
  margin: 10px 0 0;
  font-size: 12px;
}
</style>
