<template>
  <div class="page">
    <div class="head">
      <h1>我的订单</h1>
      <p class="muted">共 {{ total }} 笔</p>
    </div>

    <el-tabs v-model="activeStatus" class="tabs" @tab-change="onTabChange">
      <el-tab-pane label="全部" name="all" />
      <el-tab-pane label="待支付" name="0" />
      <el-tab-pane label="待使用" name="1" />
      <el-tab-pane label="退款中" name="5" />
      <el-tab-pane label="已完成" name="3" />
      <el-tab-pane label="已评价" name="4" />
      <el-tab-pane label="已取消" name="2" />
    </el-tabs>

    <div v-loading="loading" class="list-wrap">
      <div v-for="o in list" :key="o.id" class="order-card" @click="$router.push(`/order/${o.id}`)">
        <div class="o-head">
          <span class="o-no">订单号 {{ o.orderNo }}</span>
          <span :class="['o-status', statusClass(o.status)]">{{ o.statusText }}</span>
        </div>
        <div class="o-body">
          <div class="o-cover">
            <img :src="coverOf(o)" :alt="o.activityTitle" />
          </div>
          <div class="o-info">
            <div class="o-title ellipsis">{{ o.activityTitle }}</div>
            <div class="o-meta">
              <el-icon><Calendar /></el-icon>
              {{ o.sessionDate }} {{ t(o.startTime) }}-{{ t(o.endTime) }}
            </div>
            <div class="o-meta">
              <el-icon><LocationInformation /></el-icon>
              {{ o.venueName }}
            </div>
            <div class="o-meta">
              <el-icon><User /></el-icon>
              {{ o.peopleCount }} 人 · 联系人 {{ o.contactName }}
            </div>
          </div>
          <div class="o-right">
            <div class="o-amount">¥{{ money(o.payAmount) }}</div>
            <div v-if="o.status === 0 && o.payRemainSeconds > 0" class="o-tip">
              剩 {{ countdownOf(o) }} 自动取消
            </div>
          </div>
        </div>
        <div class="o-ops" @click.stop>
          <el-button
            v-if="o.status === 0"
            size="small"
            type="primary"
            @click="pay(o)"
          >立即支付</el-button>
          <el-button
            v-if="o.cancellable"
            size="small"
            @click="cancel(o)"
          >取消订单</el-button>
          <el-button
            v-if="o.refundable"
            size="small"
            @click="goRefund(o)"
          >申请退款</el-button>
          <el-button
            v-if="o.reviewable"
            size="small"
            type="warning"
            @click="goReview(o)"
          >去评价</el-button>
          <el-button size="small" text @click="$router.push(`/order/${o.id}`)">查看详情</el-button>
        </div>
      </div>
      <el-empty v-if="!loading && !list.length" description="还没有订单，去挑个体验吧" />
    </div>

    <div v-if="total > query.pageSize" class="pager">
      <el-pagination
        v-model:current-page="query.pageNum"
        :page-size="query.pageSize"
        :total="total"
        layout="prev, pager, next"
        background
        @current-change="load"
      />
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { orderApi } from '@/api'

const router = useRouter()
const list = ref([])
const total = ref(0)
const loading = ref(false)
const activeStatus = ref('all')
/** 每秒 +1 只用来触发倒计时重新渲染，真正的剩余时间是按 expireTime 算的 */
const tick = ref(0)
let timer = null

const query = reactive({
  pageNum: 1,
  pageSize: 10,
  status: undefined
})

function money(v) {
  return Number(v ?? 0).toFixed(2)
}

function t(v) {
  return (v || '').slice(0, 5)
}

function coverOf(o) {
  if (o.activityCover && o.activityCover.startsWith('http')) return o.activityCover
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="140" height="100">
    <rect width="140" height="100" fill="#ffe7d6"/>
    <text x="70" y="55" font-size="11" fill="#ff7a45" text-anchor="middle">${(o.activityTitle || '').slice(0, 6)}</text>
  </svg>`
  return 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(svg)
}

function statusClass(s) {
  return {
    0: 'st-wait',
    1: 'st-ok',
    2: 'st-off',
    3: 'st-done',
    4: 'st-done',
    5: 'st-warn',
    6: 'st-off'
  }[s] || ''
}

/** 倒计时以订单的 expireTime 为准重新算，避免页面停留久了数字失真 */
function countdownOf(o) {
  tick.value // 建立响应式依赖
  if (!o.expireTime) return '--'
  const left = Math.max(0, new Date(o.expireTime.replace(' ', 'T')).getTime() - Date.now())
  const m = Math.floor(left / 60000)
  const s = Math.floor((left % 60000) / 1000)
  return `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`
}

async function load() {
  loading.value = true
  try {
    const res = await orderApi.page(query)
    list.value = res.records || []
    total.value = res.total || 0
  } finally {
    loading.value = false
  }
}

function onTabChange(name) {
  query.status = name === 'all' ? undefined : Number(name)
  query.pageNum = 1
  load()
}

async function pay(o) {
  try {
    const p = await orderApi.pay(o.id)
    await orderApi.payCallback(p.paymentNo)
    ElMessage.success('支付成功')
    load()
  } catch (e) {
    /* 拦截器已提示 */
  }
}

async function cancel(o) {
  try {
    await ElMessageBox.confirm('取消后名额将释放，确定取消该订单吗？', '取消订单', {
      confirmButtonText: '确定取消',
      cancelButtonText: '再想想',
      type: 'warning'
    })
  } catch (e) {
    return
  }
  await orderApi.cancel(o.id, '用户主动取消')
  ElMessage.success('订单已取消')
  load()
}

function goRefund(o) {
  router.push(`/order/${o.id}?refund=1`)
}

function goReview(o) {
  router.push(`/order/${o.id}?review=1`)
}

onMounted(() => {
  load()
  timer = setInterval(() => (tick.value += 1), 1000)
})

onUnmounted(() => {
  clearInterval(timer)
})
</script>

<style scoped>
.head {
  display: flex;
  align-items: baseline;
  gap: 12px;
  margin-bottom: 8px;
}

.head h1 {
  font-size: 24px;
  margin: 0;
}

.tabs {
  margin-bottom: 4px;
}

.list-wrap {
  min-height: 240px;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.order-card {
  background: var(--card);
  border-radius: var(--radius);
  box-shadow: var(--shadow);
  padding: 16px 20px;
  cursor: pointer;
  transition: box-shadow 0.16s;
}

.order-card:hover {
  box-shadow: var(--shadow-lg);
}

.o-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding-bottom: 12px;
  border-bottom: 1px dashed var(--line);
  font-size: 12px;
}

.o-no {
  color: var(--ink-3);
}

.o-status {
  font-weight: 600;
  font-size: 13px;
}

.st-wait {
  color: #fa8c16;
}

.st-ok {
  color: var(--brand);
}

.st-off {
  color: var(--ink-3);
}

.st-done {
  color: #52c41a;
}

.st-warn {
  color: #f5222d;
}

.o-body {
  display: flex;
  gap: 16px;
  padding: 14px 0;
}

.o-cover {
  width: 140px;
  height: 100px;
  border-radius: 8px;
  overflow: hidden;
  flex-shrink: 0;
  background: #f2f3f5;
}

.o-cover img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.o-info {
  flex: 1;
  min-width: 0;
}

.o-title {
  font-size: 16px;
  font-weight: 600;
  margin-bottom: 10px;
}

.o-meta {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  color: var(--ink-2);
  margin-bottom: 6px;
}

.o-right {
  text-align: right;
  flex-shrink: 0;
}

.o-amount {
  font-size: 19px;
  font-weight: 700;
  color: var(--brand);
}

.o-tip {
  font-size: 12px;
  color: #fa8c16;
  margin-top: 6px;
}

.o-ops {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  padding-top: 12px;
  border-top: 1px dashed var(--line);
}

.pager {
  display: flex;
  justify-content: center;
  margin-top: 24px;
}
</style>
