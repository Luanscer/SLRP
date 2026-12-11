<template>
  <div>
    <div class="panel">
      <div class="toolbar">
        <el-radio-group v-model="status" @change="reload">
          <el-radio-button :value="undefined">全部</el-radio-button>
          <el-radio-button :value="0">待审核</el-radio-button>
          <el-radio-button :value="1">已通过</el-radio-button>
          <el-radio-button :value="2">已驳回</el-radio-button>
        </el-radio-group>
        <span class="spacer" />
        <span class="muted form-tip">
          通过后系统按规则自动退款并归还名额；驳回则订单回到待使用
        </span>
      </div>

      <el-table v-loading="loading" :data="rows" empty-text="暂无退款申请">
        <el-table-column prop="refundNo" label="退款单号" width="185">
          <template #default="{ row }">
            <span style="font-family: monospace">{{ row.refundNo }}</span>
          </template>
        </el-table-column>
        <el-table-column label="订单号" width="185">
          <template #default="{ row }">
            <span style="font-family: monospace" class="muted">{{ row.orderNo }}</span>
          </template>
        </el-table-column>
        <el-table-column label="项目" min-width="150">
          <template #default="{ row }">
            <div class="ellipsis">{{ row.activityTitle }}</div>
            <div class="muted ellipsis" style="font-size: 12px">{{ row.venueName }}</div>
          </template>
        </el-table-column>
        <el-table-column label="实付" width="100" align="right">
          <template #default="{ row }">¥{{ money(row.payAmount) }}</template>
        </el-table-column>
        <el-table-column label="应退" width="100" align="right">
          <template #default="{ row }">
            <span class="price">¥{{ money(row.refundAmount) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="手续费" width="100" align="right">
          <template #default="{ row }">
            <span :style="Number(row.feeAmount) > 0 ? 'color:#f5222d' : ''">
              ¥{{ money(row.feeAmount) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="退款原因" min-width="160">
          <template #default="{ row }">
            <span class="ellipsis" :title="row.reason">{{ row.reason }}</span>
          </template>
        </el-table-column>
        <el-table-column label="手续费规则" min-width="180">
          <template #default="{ row }">
            <span class="muted" style="font-size: 12px">{{ row.ruleSnapshot || '（免手续费）' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="95" align="center">
          <template #default="{ row }">
            <el-tag :type="refundTagType(row.status)" size="small">{{ row.statusText }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="申请时间" width="150">
          <template #default="{ row }">{{ dt(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <template v-if="row.status === 0">
              <el-button text type="success" size="small" @click="audit(row, true)">通过</el-button>
              <el-button text type="danger" size="small" @click="audit(row, false)">驳回</el-button>
            </template>
            <span v-else class="muted" style="font-size: 12px">
              {{ row.auditRemark || '已处理' }}
            </span>
          </template>
        </el-table-column>
      </el-table>

      <div class="table-pager">
        <el-pagination
          v-model:current-page="pageNum"
          v-model:page-size="pageSize"
          :total="total"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next"
          @current-change="load"
          @size-change="reload"
        />
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { merchantOrderApi } from '@/api'
import { money, dt } from '@/utils/format'

const loading = ref(false)
const rows = ref([])
const total = ref(0)
const status = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)

function refundTagType(s) {
  return s === 0 ? 'warning' : s === 1 ? 'success' : 'info'
}

async function load() {
  loading.value = true
  try {
    const page = await merchantOrderApi.refundPage({
      status: status.value,
      pageNum: pageNum.value,
      pageSize: pageSize.value
    })
    rows.value = (page && page.records) || []
    total.value = (page && page.total) || 0
  } finally {
    loading.value = false
  }
}

function reload() {
  pageNum.value = 1
  load()
}

async function audit(row, approve) {
  let remark = ''
  try {
    const result = await ElMessageBox.prompt(
      approve
        ? `确认通过退款？将退还 ¥${money(row.refundAmount)}，并把名额归还到该场次。`
        : '请填写驳回理由，用户会在订单页看到这条说明。',
      approve ? '通过退款' : '驳回退款',
      {
        confirmButtonText: '确定',
        cancelButtonText: '取消',
        inputPlaceholder: approve ? '审核备注（可选）' : '驳回理由（建议填写）',
        inputValidator: approve ? undefined : (v) => (v && v.trim() ? true : '请填写驳回理由')
      }
    )
    remark = result.value || ''
  } catch (e) {
    return
  }
  await merchantOrderApi.auditRefund(row.id, { approve, remark })
  ElMessage.success(approve ? '已通过退款' : '已驳回')
  load()
}

onMounted(load)
</script>
