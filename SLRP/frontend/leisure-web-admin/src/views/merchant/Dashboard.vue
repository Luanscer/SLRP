<template>
  <div>
    <div class="stat-grid">
      <div class="stat-card accent">
        <div class="label">今日成交额</div>
        <div class="value">¥{{ money(stats.todayAmount) }}</div>
      </div>
      <div class="stat-card">
        <div class="label">今日订单</div>
        <div class="value">{{ stats.todayOrders || 0 }}<span class="unit">单</span></div>
      </div>
      <div class="stat-card">
        <div class="label">待核销</div>
        <div class="value" :style="stats.pendingVerify > 0 ? 'color:#e8590c' : ''">
          {{ stats.pendingVerify || 0 }}<span class="unit">单</span>
        </div>
      </div>
      <div class="stat-card">
        <div class="label">待审退款</div>
        <div class="value" :style="stats.refundingOrders > 0 ? 'color:#f5222d' : ''">
          {{ stats.refundingOrders || 0 }}<span class="unit">单</span>
        </div>
      </div>
      <div class="stat-card">
        <div class="label">累计成交额</div>
        <div class="value">¥{{ money(stats.totalAmount) }}</div>
      </div>
    </div>

    <div class="panel">
      <div class="panel-title">
        <span>近期待核销订单</span>
        <el-button text type="primary" @click="$router.push('/merchant/verify')">
          去核销台
        </el-button>
      </div>
      <el-table :data="pending" size="small" empty-text="暂无待核销订单">
        <el-table-column prop="orderNo" label="订单号" width="200" />
        <el-table-column label="项目" min-width="160">
          <template #default="{ row }">{{ row.activityTitle }}</template>
        </el-table-column>
        <el-table-column label="场次" width="170">
          <template #default="{ row }">{{ sessionTime(row) }}</template>
        </el-table-column>
        <el-table-column prop="peopleCount" label="人数" width="70" align="center" />
        <el-table-column prop="contactName" label="联系人" width="100" />
        <el-table-column prop="contactPhone" label="手机号" width="130" />
        <el-table-column label="核销码" width="120">
          <template #default="{ row }">
            <span style="font-family: monospace; letter-spacing: 1px">{{ row.verifyCode }}</span>
          </template>
        </el-table-column>
        <el-table-column label="实付" width="100" align="right">
          <template #default="{ row }"><span class="price">¥{{ money(row.payAmount) }}</span></template>
        </el-table-column>
      </el-table>
    </div>

    <div class="panel">
      <div class="panel-title">经营提示</div>
      <el-alert
        v-if="stats.refundingOrders > 0"
        type="warning"
        :closable="false"
        show-icon
        :title="`有 ${stats.refundingOrders} 笔退款申请等待审核，超过 48 小时系统不会自动处理，请尽快审批。`"
        style="margin-bottom: 10px"
      />
      <el-alert
        v-if="stats.pendingVerify > 0"
        type="info"
        :closable="false"
        show-icon
        :title="`今天还有 ${stats.pendingVerify} 笔订单未核销，开场后用户无法再核销，请提醒到店登记。`"
      />
      <div v-if="!stats.refundingOrders && !stats.pendingVerify" class="muted" style="font-size: 13px">
        暂无需要处理的待办事项。
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { merchantOrderApi } from '@/api'
import { money, sessionTime } from '@/utils/format'

const stats = ref({})
const pending = ref([])

async function loadStats() {
  try {
    stats.value = await merchantOrderApi.dashboard()
  } catch (e) {
    stats.value = {}
  }
}

async function loadPending() {
  try {
    // 待使用（status=1）的订单即待核销订单
    const page = await merchantOrderApi.page({ pageNum: 1, pageSize: 8, status: 1 })
    pending.value = (page && page.records) || []
  } catch (e) {
    pending.value = []
  }
}

onMounted(() => {
  loadStats()
  loadPending()
})
</script>
