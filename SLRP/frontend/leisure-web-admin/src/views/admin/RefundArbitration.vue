<template>
  <div>
    <div class="panel">
      <div class="toolbar">
        <el-radio-group v-model="status" @change="reload">
          <el-radio-button :value="0">待审核</el-radio-button>
          <el-radio-button :value="1">已通过</el-radio-button>
          <el-radio-button :value="2">已驳回</el-radio-button>
          <el-radio-button :value="undefined">全部</el-radio-button>
        </el-radio-group>
        <span class="spacer" />
        <span class="muted form-tip">平台仲裁：商家未及时处理的争议退款可在此直接审批</span>
      </div>

      <el-table v-loading="loading" :data="rows" empty-text="暂无退款单">
        <el-table-column prop="refundNo" label="退款单号" width="185">
          <template #default="{ row }">
            <span style="font-family: monospace">{{ row.refundNo }}</span>
          </template>
        </el-table-column>
        <el-table-column label="订单 / 用户" width="200">
          <template #default="{ row }">
            <div style="font-family: monospace; font-size: 12px">{{ row.orderNo }}</div>
            <div class="muted" style="font-size: 12px">
              {{ row.userNickname || '用户 ' + row.userId }}
            </div>
          </template>
        </el-table-column>
        <el-table-column label="项目 / 门店" min-width="170">
          <template #default="{ row }">
            <div class="ellipsis">{{ row.activityTitle }}</div>
            <div class="muted ellipsis" style="font-size: 12px">{{ row.venueName }}</div>
          </template>
        </el-table-column>
        <el-table-column label="实付 / 应退" width="130" align="right">
          <template #default="{ row }">
            <div class="muted" style="font-size: 12px">¥{{ money(row.payAmount) }}</div>
            <div class="price">¥{{ money(row.refundAmount) }}</div>
          </template>
        </el-table-column>
        <el-table-column label="手续费" width="95" align="right">
          <template #default="{ row }">
            <span :style="Number(row.feeAmount) > 0 ? 'color:#f5222d' : ''">
              ¥{{ money(row.feeAmount) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="退款原因" min-width="150">
          <template #default="{ row }">
            <span class="ellipsis" :title="row.reason">{{ row.reason }}</span>
          </template>
        </el-table-column>
        <el-table-column label="规则快照" min-width="170">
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
            <span v-else class="muted" style="font-size: 12px">{{ row.auditRemark || '已处理' }}</span>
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
import { adminOrderApi } from '@/api'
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
    const page = await adminOrderApi.refundPage({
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
        ? `平台仲裁通过：退还 ¥${money(row.refundAmount)}（含手续费 ¥${money(row.feeAmount)} 的规则计算），并归还场次名额。`
        : '请填写驳回理由，用户与商家都会看到。',
      approve ? '通过退款' : '驳回退款',
      {
        confirmButtonText: '确定',
        cancelButtonText: '取消',
        inputPlaceholder: approve ? '仲裁备注（可选）' : '驳回理由',
        inputValidator: approve ? undefined : (v) => (v && v.trim() ? true : '请填写驳回理由')
      }
    )
    remark = result.value || ''
  } catch (e) {
    return
  }
  await adminOrderApi.auditRefund(row.id, { approve, remark })
  ElMessage.success(approve ? '已通过' : '已驳回')
  load()
}

onMounted(load)
</script>
