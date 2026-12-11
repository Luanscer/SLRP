<template>
  <div>
    <div class="panel">
      <div class="panel-title">到店核销</div>
      <el-alert
        type="info"
        :closable="false"
        show-icon
        title="核销是不可逆操作：一笔订单只能核销一次。请先「查询」确认订单信息，再点「确认核销」。"
        style="margin-bottom: 16px"
      />

      <div class="verify-box">
        <el-radio-group v-model="mode" style="margin-bottom: 14px">
          <el-radio-button value="code">按核销码</el-radio-button>
          <el-radio-button value="orderNo">按订单号</el-radio-button>
        </el-radio-group>

        <div class="verify-input">
          <el-input
            v-model="keyword"
            :placeholder="mode === 'code' ? '请输入用户出示的 8 位核销码' : '请输入订单号'"
            size="large"
            clearable
            @keyup.enter="search"
          >
            <template #prefix>
              <el-icon><Postcard /></el-icon>
            </template>
          </el-input>
          <el-button type="primary" size="large" :loading="searching" @click="search">查询</el-button>
          <el-button size="large" @click="reset">清空</el-button>
        </div>
      </div>

      <template v-if="preview">
        <el-divider content-position="left">订单信息</el-divider>
        <div class="preview-card" :class="{ danger: !canVerify }">
          <div class="preview-head">
            <div>
              <div class="title">{{ preview.activityTitle }}</div>
              <div class="muted" style="font-size: 13px">{{ preview.venueName }}</div>
            </div>
            <el-tag :type="orderStatusType(preview.status)" size="large">{{ preview.statusText }}</el-tag>
          </div>

          <el-descriptions :column="3" border size="small" style="margin-top: 14px">
            <el-descriptions-item label="订单号">{{ preview.orderNo }}</el-descriptions-item>
            <el-descriptions-item label="场次">{{ sessionTime(preview) }}</el-descriptions-item>
            <el-descriptions-item label="人数">{{ preview.peopleCount }} 人</el-descriptions-item>
            <el-descriptions-item label="联系人">{{ preview.contactName }}</el-descriptions-item>
            <el-descriptions-item label="手机号">{{ preview.contactPhone }}</el-descriptions-item>
            <el-descriptions-item label="实付">¥{{ money(preview.payAmount) }}</el-descriptions-item>
          </el-descriptions>

          <el-alert
            v-if="!canVerify"
            type="error"
            :closable="false"
            show-icon
            :title="`该订单状态为「${preview.statusText}」，不能核销。只有「待使用」的订单才能核销。`"
            style="margin-top: 14px"
          />

          <div style="margin-top: 16px; display: flex; gap: 10px">
            <el-button
              type="success"
              size="large"
              :disabled="!canVerify"
              :loading="verifying"
              @click="doVerify"
            >
              确认核销
            </el-button>
            <el-button size="large" @click="reset">取消</el-button>
          </div>
        </div>
      </template>
    </div>

    <div class="panel">
      <div class="panel-title">
        <span>待核销订单</span>
        <el-button text type="primary" @click="loadPending">刷新</el-button>
      </div>
      <el-table v-loading="loadingPending" :data="pending" size="small" empty-text="暂无待核销订单">
        <el-table-column prop="orderNo" label="订单号" width="195">
          <template #default="{ row }">
            <span style="font-family: monospace">{{ row.orderNo }}</span>
          </template>
        </el-table-column>
        <el-table-column label="项目" min-width="150">
          <template #default="{ row }">{{ row.activityTitle }}</template>
        </el-table-column>
        <el-table-column label="场次" width="165">
          <template #default="{ row }">{{ sessionTime(row) }}</template>
        </el-table-column>
        <el-table-column prop="peopleCount" label="人数" width="70" align="center" />
        <el-table-column label="联系人" width="150">
          <template #default="{ row }">
            <div>{{ row.contactName }}</div>
            <div class="muted" style="font-size: 12px">{{ row.contactPhone }}</div>
          </template>
        </el-table-column>
        <el-table-column label="核销码" width="120">
          <template #default="{ row }">
            <span style="font-family: monospace; letter-spacing: 1px">{{ row.verifyCode }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="100">
          <template #default="{ row }">
            <el-button text type="primary" size="small" @click="fillFromRow(row)">核销</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <div class="panel">
      <div class="panel-title">
        <span>核销记录</span>
        <el-button text type="primary" @click="loadRecords">刷新</el-button>
      </div>
      <el-table v-loading="loadingRecords" :data="records" size="small" empty-text="暂无核销记录">
        <el-table-column prop="orderNo" label="订单号" width="195">
          <template #default="{ row }">
            <span style="font-family: monospace">{{ row.orderNo }}</span>
          </template>
        </el-table-column>
        <el-table-column label="核销码" width="120">
          <template #default="{ row }">
            <span style="font-family: monospace">{{ row.verifyCode }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="peopleCount" label="人数" width="80" align="center" />
        <el-table-column label="操作员 ID" width="110" align="center">
          <template #default="{ row }">{{ row.operatorId || '—' }}</template>
        </el-table-column>
        <el-table-column label="核销时间" width="170">
          <template #default="{ row }">{{ dt(row.verifyTime || row.createTime) }}</template>
        </el-table-column>
      </el-table>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { verifyApi } from '@/api'
import { money, dt, sessionTime, orderStatusType } from '@/utils/format'

const mode = ref('code')
const keyword = ref('')
const searching = ref(false)
const verifying = ref(false)
const preview = ref(null)

const pending = ref([])
const records = ref([])
const loadingPending = ref(false)
const loadingRecords = ref(false)

const canVerify = computed(() => preview.value && preview.value.status === 1)

async function search() {
  const kw = (keyword.value || '').trim()
  if (!kw) {
    ElMessage.warning(mode.value === 'code' ? '请输入核销码' : '请输入订单号')
    return
  }
  if (mode.value === 'orderNo') {
    // 没有「按订单号预览」的接口，订单号模式下直接进入二次确认后核销，由服务端校验状态
    preview.value = null
    await doVerify()
    return
  }
  searching.value = true
  try {
    preview.value = await verifyApi.preview(kw)
  } catch (e) {
    preview.value = null
  } finally {
    searching.value = false
  }
}

async function doVerify() {
  const kw = (keyword.value || '').trim()
  if (!kw) {
    ElMessage.warning(mode.value === 'code' ? '请输入核销码' : '请输入订单号')
    return
  }
  const tip =
    mode.value === 'code'
      ? `确认核销核销码 ${kw} 的订单？核销后不可撤销。`
      : `确认核销订单 ${kw}？核销后不可撤销。`
  try {
    await ElMessageBox.confirm(tip, '确认核销', { type: 'warning', confirmButtonText: '确认核销' })
  } catch (e) {
    return
  }
  verifying.value = true
  try {
    const result =
      mode.value === 'code'
        ? await verifyApi.verifyByCode({ verifyCode: kw })
        : await verifyApi.verifyByOrderNo({ orderNo: kw })
    ElMessage.success(`核销成功：${result.orderNo}`)
    // 核销成功后展示结果，状态已变成已完成
    preview.value = result
    keyword.value = ''
    loadPending()
    loadRecords()
  } finally {
    verifying.value = false
  }
}

function fillFromRow(row) {
  mode.value = 'code'
  keyword.value = row.verifyCode
  preview.value = row
  window.scrollTo({ top: 0, behavior: 'smooth' })
}

function reset() {
  keyword.value = ''
  preview.value = null
}

async function loadPending() {
  loadingPending.value = true
  try {
    pending.value = (await verifyApi.pending({})) || []
  } catch (e) {
    pending.value = []
  } finally {
    loadingPending.value = false
  }
}

async function loadRecords() {
  loadingRecords.value = true
  try {
    const page = await verifyApi.records({ pageNum: 1, pageSize: 20 })
    records.value = (page && page.records) || []
  } catch (e) {
    records.value = []
  } finally {
    loadingRecords.value = false
  }
}

onMounted(() => {
  loadPending()
  loadRecords()
})
</script>

<style scoped>
.verify-box {
  max-width: 720px;
}

.verify-input {
  display: flex;
  gap: 10px;
}

.preview-card {
  border: 1px solid var(--line);
  border-left: 4px solid #52c41a;
  border-radius: 10px;
  padding: 18px 20px;
  background: #fcfefb;
}

.preview-card.danger {
  border-left-color: #f5222d;
  background: #fffbfb;
}

.preview-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 16px;
}

.preview-head .title {
  font-size: 17px;
  font-weight: 600;
  margin-bottom: 4px;
}
</style>
