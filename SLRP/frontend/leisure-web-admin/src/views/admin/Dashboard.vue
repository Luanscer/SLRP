<template>
  <div>
    <div class="stat-grid">
      <div class="stat-card accent">
        <div class="label">累计成交额</div>
        <div class="value">¥{{ money(stats.totalAmount) }}</div>
      </div>
      <div class="stat-card">
        <div class="label">订单总数</div>
        <div class="value">{{ stats.totalOrders || 0 }}<span class="unit">单</span></div>
      </div>
      <div class="stat-card">
        <div class="label">有效订单（已支付）</div>
        <div class="value">{{ stats.paidOrders || 0 }}<span class="unit">单</span></div>
      </div>
      <div class="stat-card">
        <div class="label">退款处理中</div>
        <div class="value" :style="stats.refundingOrders > 0 ? 'color:#f5222d' : ''">
          {{ stats.refundingOrders || 0 }}<span class="unit">单</span>
        </div>
      </div>
    </div>

    <div class="panel">
      <div class="panel-title">
        <span>平台运营快照</span>
        <el-select v-model="days" style="width: 130px" @change="loadStats">
          <el-option label="近 7 天" :value="7" />
          <el-option label="近 30 天" :value="30" />
          <el-option label="近 90 天" :value="90" />
        </el-select>
      </div>
      <el-row :gutter="16">
        <el-col :span="8">
          <div class="mini">
            <div class="mini-label">客单价</div>
            <div class="mini-value">¥{{ money(avgTicket) }}</div>
            <div class="muted" style="font-size: 12px">成交额 / 有效订单数</div>
          </div>
        </el-col>
        <el-col :span="8">
          <div class="mini">
            <div class="mini-label">订单支付率</div>
            <div class="mini-value">{{ payRate }}%</div>
            <div class="muted" style="font-size: 12px">有效订单 / 订单总数</div>
          </div>
        </el-col>
        <el-col :span="8">
          <div class="mini">
            <div class="mini-label">退款占比</div>
            <div class="mini-value" :style="refundRate > 20 ? 'color:#f5222d' : ''">{{ refundRate }}%</div>
            <div class="muted" style="font-size: 12px">处理中退款 / 有效订单</div>
          </div>
        </el-col>
      </el-row>
    </div>

    <el-row :gutter="16">
      <el-col :span="14">
        <div class="panel">
          <div class="panel-title">成交额趋势</div>
          <div ref="chartRef" style="height: 300px"></div>
          <div class="muted" style="font-size: 12px; text-align: center">
            按订单创建日期聚合，仅统计已支付/已完成/已评价订单（退款的订单不计入成交额）
          </div>
        </div>
      </el-col>
      <el-col :span="10">
        <div class="panel">
          <div class="panel-title">待处理事项</div>
          <div class="todo-list">
            <div class="todo" @click="$router.push('/admin/merchants')">
              <el-icon class="ico"><Stamp /></el-icon>
              <div>
                <div class="todo-title">商家入驻审核</div>
                <div class="muted" style="font-size: 12px">查看待审核的商家资质</div>
              </div>
              <el-icon><ArrowRight /></el-icon>
            </div>
            <div class="todo" @click="$router.push('/admin/refunds')">
              <el-icon class="ico"><Money /></el-icon>
              <div>
                <div class="todo-title">退款仲裁</div>
                <div class="muted" style="font-size: 12px">
                  {{ stats.refundingOrders || 0 }} 笔退款进行中
                </div>
              </div>
              <el-icon><ArrowRight /></el-icon>
            </div>
            <div class="todo" @click="$router.push('/admin/reviews')">
              <el-icon class="ico"><ChatDotSquare /></el-icon>
              <div>
                <div class="todo-title">评价审核</div>
                <div class="muted" style="font-size: 12px">处理违规或敏感评价</div>
              </div>
              <el-icon><ArrowRight /></el-icon>
            </div>
          </div>
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onBeforeUnmount, nextTick } from 'vue'
import * as echarts from 'echarts'
import { adminOrderApi } from '@/api'
import { money } from '@/utils/format'

const stats = ref({})
const days = ref(30)
const chartRef = ref(null)
let chart = null

const avgTicket = computed(() => {
  const paid = Number(stats.value.paidOrders || 0)
  if (!paid) return 0
  return Number(stats.value.totalAmount || 0) / paid
})

const payRate = computed(() => {
  const total = Number(stats.value.totalOrders || 0)
  if (!total) return 0
  return ((Number(stats.value.paidOrders || 0) / total) * 100).toFixed(1)
})

const refundRate = computed(() => {
  const paid = Number(stats.value.paidOrders || 0)
  if (!paid) return 0
  return ((Number(stats.value.refundingOrders || 0) / paid) * 100).toFixed(1)
})

async function loadStats() {
  try {
    stats.value = await adminOrderApi.overview({ days: days.value })
  } catch (e) {
    stats.value = {}
  }
  renderChart()
}

/**
 * 成交额趋势：直接画后端返回的按日聚合数据（overview 的 trend 字段）。
 * 后端已把没有成交的日期补成 0，所以这里不需要再造数据；
 * 只有后端异常拿不到数据时才退化为空图，而不是画一条假曲线。
 */
function renderChart() {
  if (!chartRef.value) return
  if (!chart) chart = echarts.init(chartRef.value)

  const trend = Array.isArray(stats.value.trend) ? stats.value.trend : []
  const labels = trend.map((p) => {
    const s = String(p.date || '')
    return s.length >= 10 ? `${Number(s.slice(5, 7))}/${Number(s.slice(8, 10))}` : s
  })
  const values = trend.map((p) => Number(p.amount || 0))

  chart.setOption({
    grid: { left: 50, right: 20, top: 24, bottom: 30 },
    tooltip: { trigger: 'axis', valueFormatter: (v) => '¥' + Number(v).toFixed(2) },
    xAxis: {
      type: 'category',
      data: labels,
      axisLine: { lineStyle: { color: '#e5e6eb' } },
      axisLabel: { color: '#86909c', fontSize: 11 }
    },
    yAxis: {
      type: 'value',
      splitLine: { lineStyle: { color: '#f2f3f5' } },
      axisLabel: { color: '#86909c', fontSize: 11 }
    },
    series: [
      {
        type: 'line',
        smooth: true,
        data: values,
        symbol: 'none',
        lineStyle: { width: 2, color: '#ff7a45' },
        areaStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: 'rgba(255,122,69,0.28)' },
            { offset: 1, color: 'rgba(255,122,69,0.02)' }
          ])
        }
      }
    ]
  })
}

function onResize() {
  if (chart) chart.resize()
}

onMounted(async () => {
  await loadStats()
  await nextTick()
  renderChart()
  window.addEventListener('resize', onResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', onResize)
  if (chart) {
    chart.dispose()
    chart = null
  }
})
</script>

<style scoped>
.mini {
  padding: 6px 4px;
}

.mini-label {
  color: var(--ink-3);
  font-size: 13px;
  margin-bottom: 6px;
}

.mini-value {
  font-size: 22px;
  font-weight: 600;
  margin-bottom: 4px;
}

.todo-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.todo {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 14px;
  border: 1px solid var(--line);
  border-radius: 8px;
  cursor: pointer;
  transition: all 0.15s;
}

.todo:hover {
  border-color: var(--brand);
  background: #fff9f5;
}

.todo .ico {
  font-size: 20px;
  color: var(--brand-dark);
}

.todo-title {
  font-weight: 600;
  margin-bottom: 3px;
}

.todo > div {
  flex: 1;
}
</style>
