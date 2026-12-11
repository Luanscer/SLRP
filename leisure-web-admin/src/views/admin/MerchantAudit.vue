<template>
  <div>
    <div class="panel">
      <div class="toolbar">
        <el-tabs v-model="activeTab" style="width: 100%" @tab-change="onTabChange">
          <el-tab-pane label="待审核" name="0" />
          <el-tab-pane label="已通过" name="1" />
          <el-tab-pane label="已驳回" name="2" />
          <el-tab-pane label="全部" name="all" />
        </el-tabs>
      </div>
      <el-alert
        type="info"
        :closable="false"
        show-icon
        title="商家必须审核通过后才能新增门店与项目；驳回时请填写具体原因，商家会在入驻页看到。"
        style="margin-bottom: 14px"
      />

      <el-table v-loading="loading" :data="rows" empty-text="暂无商家申请">
        <el-table-column label="商家名称" min-width="200">
          <template #default="{ row }">
            <div style="font-weight: 600">{{ row.merchantName }}</div>
            <div class="muted" style="font-size: 12px">执照号：{{ row.licenseNo || '—' }}</div>
          </template>
        </el-table-column>
        <el-table-column label="联系人" width="150">
          <template #default="{ row }">
            <div>{{ row.contactName }}</div>
            <div class="muted" style="font-size: 12px">{{ row.contactPhone }}</div>
          </template>
        </el-table-column>
        <el-table-column prop="email" label="邮箱" width="180" />
        <el-table-column label="简介" min-width="200">
          <template #default="{ row }">
            <span class="ellipsis" :title="row.description">{{ row.description || '—' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="auditType(row.auditStatus)" size="small">
              {{ auditText(row.auditStatus) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="申请 / 审核时间" width="160">
          <template #default="{ row }">
            <div>{{ dt(row.createTime) }}</div>
            <div class="muted" style="font-size: 12px" v-if="row.auditTime">
              审于 {{ dt(row.auditTime) }}
            </div>
          </template>
        </el-table-column>
        <el-table-column label="审核备注" min-width="160">
          <template #default="{ row }">
            <span class="muted" style="font-size: 12px">{{ row.auditRemark || '—' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="140" fixed="right">
          <template #default="{ row }">
            <template v-if="row.auditStatus === 0">
              <el-button text type="success" size="small" @click="audit(row, 1)">通过</el-button>
              <el-button text type="danger" size="small" @click="audit(row, 2)">驳回</el-button>
            </template>
            <span v-else class="muted" style="font-size: 12px">已处理</span>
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
import { adminMerchantApi } from '@/api'
import { dt } from '@/utils/format'

const loading = ref(false)
const rows = ref([])
const total = ref(0)
const activeTab = ref('0')
const auditStatus = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)

function auditText(s) {
  return s === 0 ? '待审核' : s === 1 ? '已通过' : s === 2 ? '已驳回' : '未知'
}

function auditType(s) {
  return s === 0 ? 'warning' : s === 1 ? 'success' : 'danger'
}

async function load() {
  loading.value = true
  try {
    const page = await adminMerchantApi.page({
      auditStatus: auditStatus.value,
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

function onTabChange(name) {
  auditStatus.value = name === 'all' ? undefined : Number(name)
  reload()
}

async function audit(row, status) {
  let remark = ''
  try {
    const result = await ElMessageBox.prompt(
      status === 1
        ? `确认通过「${row.merchantName}」的入驻申请？通过后该商家可新增门店与项目。`
        : `请填写驳回「${row.merchantName}」的原因，商家会看到这条说明。`,
      status === 1 ? '通过入驻' : '驳回入驻',
      {
        confirmButtonText: '确定',
        cancelButtonText: '取消',
        inputPlaceholder: status === 1 ? '审核备注（可选）' : '驳回原因',
        inputValidator: status === 1 ? undefined : (v) => (v && v.trim() ? true : '请填写驳回原因')
      }
    )
    remark = result.value || ''
  } catch (e) {
    return
  }
  await adminMerchantApi.audit(row.id, { auditStatus: status, remark })
  ElMessage.success(status === 1 ? '已通过' : '已驳回')
  load()
}

onMounted(load)
</script>
