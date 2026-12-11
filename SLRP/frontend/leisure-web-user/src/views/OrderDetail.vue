<template>
  <div v-loading="loading" class="page">
    <template v-if="order">
      <div class="head">
        <h1>订单详情</h1>
        <el-tag :type="tagType" size="large">{{ order.statusText }}</el-tag>
      </div>

      <!-- 待支付：倒计时条 -->
      <div v-if="order.status === 0" class="notify-bar">
        <el-icon><AlarmClock /></el-icon>
        <span>
          请在 <b>{{ leftText }}</b> 内完成支付，超时订单将自动取消并释放名额
        </span>
        <el-button type="primary" @click="pay" :loading="paying">立即支付</el-button>
      </div>

      <!-- 待使用：核销码 -->
      <div v-if="order.status === 1" class="card verify-card">
        <div class="v-left">
          <div class="v-label">到场核销码</div>
          <div class="v-code">{{ order.verifyCode }}</div>
          <div class="v-tip">到场后向门店工作人员出示此码，或提供订单号</div>
        </div>
        <div class="v-right">
          <div class="qr-box">
            <!-- 用纯 CSS 生成占位图形，真实项目可换二维码库；此处核销码本身才是凭据 -->
            <div v-for="i in 64" :key="i" :class="['qr-cell', { on: qrBit(i) }]" />
          </div>
        </div>
      </div>

      <!-- 场次卡 -->
      <div class="card">
        <div class="sec-title">预约信息</div>
        <div class="act-row">
          <div class="a-cover">
            <img :src="coverOf()" :alt="order.activityTitle" />
          </div>
          <div class="a-info">
            <div class="a-title">{{ order.activityTitle }}</div>
            <div class="a-line">
              <el-icon><Calendar /></el-icon>
              {{ order.sessionDate }} {{ t(order.startTime) }} - {{ t(order.endTime) }}
            </div>
            <div class="a-line">
              <el-icon><LocationInformation /></el-icon>
              {{ order.venueName }} · {{ order.venueAddress }}
            </div>
            <div class="a-line">
              <el-icon><User /></el-icon>
              {{ order.peopleCount }} 人 · {{ order.contactName }} {{ order.contactPhone }}
            </div>
            <div class="a-line" v-if="order.remark">
              <el-icon><ChatLineSquare /></el-icon>
              {{ order.remark }}
            </div>
          </div>
        </div>
      </div>

      <!-- 金额 -->
      <div class="card">
        <div class="sec-title">费用明细</div>
        <div class="amt-row">
          <span>单价 × 人数</span>
          <span>¥{{ money(order.unitPrice) }} × {{ order.peopleCount }}</span>
        </div>
        <div class="amt-row">
          <span>订单金额</span>
          <span>¥{{ money(order.totalAmount) }}</span>
        </div>
        <div class="amt-row" v-if="Number(order.discountAmount) > 0">
          <span>优惠合计</span>
          <span class="minus">-¥{{ money(order.discountAmount) }}</span>
        </div>
        <div class="amt-total">
          <span>实付金额</span>
          <span class="pay">¥{{ money(order.payAmount) }}</span>
        </div>
        <div v-if="order.refundNo" class="refund-block">
          <div class="amt-row">
            <span>退款单号</span>
            <span>{{ order.refundNo }}</span>
          </div>
          <div class="amt-row">
            <span>退款金额 / 手续费</span>
            <span class="minus">¥{{ money(order.refundAmount) }} / ¥{{ money(order.refundFee) }}</span>
          </div>
          <div class="amt-row" v-if="order.refundReason">
            <span>退款原因</span>
            <span>{{ order.refundReason }}</span>
          </div>
        </div>
      </div>

      <!-- 订单信息 -->
      <div class="card">
        <div class="sec-title">订单信息</div>
        <el-descriptions :column="2" size="small">
          <el-descriptions-item label="订单号">{{ order.orderNo }}</el-descriptions-item>
          <el-descriptions-item label="下单时间">{{ fmt(order.createTime) }}</el-descriptions-item>
          <el-descriptions-item label="支付时间">{{ fmt(order.payTime) || '—' }}</el-descriptions-item>
          <el-descriptions-item label="核销时间">{{ fmt(order.verifyTime) || '—' }}</el-descriptions-item>
          <el-descriptions-item label="取消时间">{{ fmt(order.cancelTime) || '—' }}</el-descriptions-item>
          <el-descriptions-item label="取消原因">{{ order.cancelReason || '—' }}</el-descriptions-item>
        </el-descriptions>
      </div>

      <!-- 底部操作 -->
      <div class="foot-ops">
        <el-button v-if="order.cancellable" @click="cancel">取消订单</el-button>
        <el-button v-if="order.refundable" type="warning" @click="openRefund">申请退款</el-button>
        <el-button v-if="order.reviewable" type="primary" @click="openReview">去评价</el-button>
        <el-button v-if="order.status === 0" type="primary" @click="pay">立即支付</el-button>
      </div>

      <!-- 退款弹窗 -->
      <el-dialog v-model="refundVisible" title="申请退款" width="440px">
        <el-alert
          type="info"
          :closable="false"
          show-icon
          :title="order.refundRuleTextHint || '退款金额将按阶梯退改规则计算'"
          class="mb16"
        />
        <el-form label-width="70px">
          <el-form-item label="退款原因">
            <el-input v-model="refundReason" type="textarea" :rows="3" maxlength="100" show-word-limit
              placeholder="请说明退款原因" />
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="refundVisible = false">取消</el-button>
          <el-button type="primary" :loading="refunding" @click="submitRefund">提交申请</el-button>
        </template>
      </el-dialog>

      <!-- 评价弹窗 -->
      <el-dialog v-model="reviewVisible" title="评价这次体验" width="480px">
        <el-form label-width="60px">
          <el-form-item label="评分">
            <el-rate v-model="reviewForm.rating" show-text :texts="['很差', '较差', '一般', '满意', '非常满意']" />
          </el-form-item>
          <el-form-item label="内容">
            <el-input v-model="reviewForm.content" type="textarea" :rows="4" maxlength="1000"
              show-word-limit placeholder="说说场地、服务、体验感受…" />
          </el-form-item>
          <el-form-item label="匿名">
            <el-switch v-model="reviewForm.anonymous" />
            <span class="muted" style="margin-left: 10px">匿名后昵称头像不展示</span>
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="reviewVisible = false">取消</el-button>
          <el-button type="primary" :loading="reviewing" @click="submitReview">提交评价</el-button>
        </template>
      </el-dialog>
    </template>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { orderApi } from '@/api'

const route = useRoute()
const router = useRouter()

const order = ref(null)
const loading = ref(false)
const paying = ref(false)
const refundVisible = ref(false)
const refunding = ref(false)
const refundReason = ref('')
const reviewVisible = ref(false)
const reviewing = ref(false)
const reviewForm = ref({ orderId: null, rating: 5, content: '', anonymous: false })
const now = ref(Date.now())
let timer = null

const tagType = computed(() => {
  const s = order.value?.status
  return { 0: 'warning', 1: 'primary', 2: 'info', 3: 'success', 4: 'success', 5: 'danger', 6: 'info' }[s] || 'info'
})

const leftText = computed(() => {
  if (!order.value?.expireTime) return '--:--'
  const left = Math.max(0, new Date(order.value.expireTime.replace(' ', 'T')).getTime() - now.value)
  const m = Math.floor(left / 60000)
  const s = Math.floor((left % 60000) / 1000)
  return `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`
})

function money(v) {
  return Number(v ?? 0).toFixed(2)
}

function t(v) {
  return (v || '').slice(0, 5)
}

function fmt(v) {
  return v ? String(v).replace('T', ' ').slice(0, 19) : ''
}

function coverOf() {
  const o = order.value
  if (o?.activityCover && o.activityCover.startsWith('http')) return o.activityCover
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="150" height="110">
    <rect width="150" height="110" fill="#ffe7d6"/>
    <text x="75" y="60" font-size="11" fill="#ff7a45" text-anchor="middle">${(o?.activityTitle || '').slice(0, 7)}</text>
  </svg>`
  return 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(svg)
}

/**
 * 核销码的装饰性图案：用核销码字符的哈希决定格子的黑白，
 * 同一核销码每次都渲染出同样的图案，纯粹为了视觉提示，不承担识别功能。
 */
function qrBit(i) {
  const code = order.value?.verifyCode || '00000000'
  const ch = code.charCodeAt(i % code.length)
  return (ch * (i + 7)) % 3 !== 0
}

async function load() {
  loading.value = true
  try {
    order.value = await orderApi.detail(route.params.orderId)
  } finally {
    loading.value = false
  }
}

async function pay() {
  paying.value = true
  try {
    const p = await orderApi.pay(order.value.id)
    await orderApi.payCallback(p.paymentNo)
    ElMessage.success('支付成功')
    await load()
  } finally {
    paying.value = false
  }
}

async function cancel() {
  try {
    await ElMessageBox.confirm('取消后名额会释放给其他人，确定取消吗？', '取消订单', {
      confirmButtonText: '确定取消',
      cancelButtonText: '再想想',
      type: 'warning'
    })
  } catch (e) {
    return
  }
  await orderApi.cancel(order.value.id, '用户主动取消')
  ElMessage.success('订单已取消')
  await load()
}

function openRefund() {
  refundReason.value = ''
  refundVisible.value = true
}

async function submitRefund() {
  if (!refundReason.value.trim()) {
    ElMessage.warning('请填写退款原因')
    return
  }
  refunding.value = true
  try {
    await orderApi.applyRefund(order.value.id, { reason: refundReason.value })
    ElMessage.success('退款申请已提交，等待商家审核')
    refundVisible.value = false
    await load()
  } finally {
    refunding.value = false
  }
}

function openReview() {
  reviewForm.value = { orderId: order.value.id, rating: 5, content: '', anonymous: false }
  reviewVisible.value = true
}

async function submitReview() {
  if (!reviewForm.value.rating) {
    ElMessage.warning('请先打分')
    return
  }
  reviewing.value = true
  try {
    await orderApi.createReview(reviewForm.value)
    ElMessage.success('评价成功，感谢反馈')
    reviewVisible.value = false
    await load()
  } finally {
    reviewing.value = false
  }
}

onMounted(async () => {
  await load()
  if (route.query.refund === '1' && order.value?.refundable) openRefund()
  if (route.query.review === '1' && order.value?.reviewable) openReview()
  timer = setInterval(() => (now.value = Date.now()), 1000)
})

onUnmounted(() => clearInterval(timer))
</script>

<style scoped>
.head {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-bottom: 18px;
}

.head h1 {
  font-size: 24px;
  margin: 0;
}

.notify-bar {
  display: flex;
  align-items: center;
  gap: 10px;
  background: #fff7e6;
  border: 1px solid #ffd591;
  color: #ad6800;
  border-radius: var(--radius);
  padding: 14px 18px;
  margin-bottom: 16px;
  font-size: 14px;
}

.notify-bar b {
  color: #fa8c16;
  font-size: 16px;
}

.notify-bar .el-button {
  margin-left: auto;
}

.card {
  margin-bottom: 16px;
}

.sec-title {
  font-size: 15px;
  font-weight: 600;
  margin-bottom: 14px;
}

.verify-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  background: linear-gradient(120deg, #fff7f2, #fff);
  border: 1px solid #ffd8bf;
}

.v-label {
  font-size: 13px;
  color: var(--ink-3);
  margin-bottom: 8px;
}

.v-code {
  font-size: 34px;
  font-weight: 700;
  letter-spacing: 6px;
  color: var(--brand);
  font-family: 'SF Mono', Consolas, monospace;
}

.v-tip {
  font-size: 12px;
  color: var(--ink-3);
  margin-top: 8px;
}

.qr-box {
  width: 120px;
  height: 120px;
  display: grid;
  grid-template-columns: repeat(8, 1fr);
  grid-template-rows: repeat(8, 1fr);
  gap: 2px;
  padding: 6px;
  background: #fff;
  border: 1px solid var(--line);
  border-radius: 8px;
}

.qr-cell {
  border-radius: 1px;
}

.qr-cell.on {
  background: #1f2329;
}

.act-row {
  display: flex;
  gap: 16px;
}

.a-cover {
  width: 150px;
  height: 110px;
  border-radius: 8px;
  overflow: hidden;
  flex-shrink: 0;
  background: #f2f3f5;
}

.a-cover img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.a-title {
  font-size: 17px;
  font-weight: 600;
  margin-bottom: 12px;
}

.a-line {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  color: var(--ink-2);
  margin-bottom: 8px;
}

.amt-row {
  display: flex;
  justify-content: space-between;
  font-size: 13px;
  color: var(--ink-2);
  padding: 7px 0;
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
  font-size: 24px;
  font-weight: 700;
}

.refund-block {
  margin-top: 14px;
  padding-top: 12px;
  border-top: 1px dashed var(--line);
}

.foot-ops {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 20px;
}

.mb16 {
  margin-bottom: 16px;
}
</style>
