<template>
  <div>
    <div class="panel">
      <div class="toolbar">
        <el-input
          v-model="keyword"
          placeholder="门店名称 / 地址关键词"
          clearable
          style="width: 240px"
          @keyup.enter="reload"
          @clear="reload"
        />
        <el-input v-model="city" placeholder="城市" clearable style="width: 140px" @keyup.enter="reload" />
        <el-button type="primary" @click="reload">查询</el-button>
        <el-button @click="reset">重置</el-button>
        <span class="spacer" />
        <span class="muted form-tip">含已下线门店，用于平台巡检</span>
      </div>

      <el-table v-loading="loading" :data="rows" empty-text="没有匹配的门店">
        <el-table-column label="门店" min-width="240">
          <template #default="{ row }">
            <div style="display: flex; gap: 10px; align-items: center">
              <img v-if="row.coverImage" :src="coverUrl(row.coverImage, row.venueName)" class="thumb" alt="" />
              <div v-else class="cover-ph">门店</div>
              <div style="min-width: 0">
                <div class="ellipsis" style="font-weight: 600">{{ row.venueName }}</div>
                <div class="muted ellipsis" style="font-size: 12px">{{ row.address }}</div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="merchantName" label="所属商家" width="160" />
        <el-table-column prop="city" label="城市" width="90" />
        <el-table-column prop="phone" label="电话" width="130" />
        <el-table-column prop="activityCount" label="项目" width="70" align="center" />
        <el-table-column label="评分" width="85" align="center">
          <template #default="{ row }">
            <span class="price">{{ row.rating || '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="orderCount" label="成交" width="80" align="center" />
        <el-table-column label="状态" width="95" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
              {{ row.status === 1 ? '营业中' : '已下线' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <el-button
              v-if="row.status === 1"
              text
              type="danger"
              size="small"
              @click="offline(row)"
            >
              强制下线
            </el-button>
            <span v-else class="muted" style="font-size: 12px">已下线</span>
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
import { adminVenueApi } from '@/api'
import { coverUrl } from '@/utils/format'

const loading = ref(false)
const rows = ref([])
const total = ref(0)
const keyword = ref('')
const city = ref('')
const pageNum = ref(1)
const pageSize = ref(10)

async function load() {
  loading.value = true
  try {
    const page = await adminVenueApi.venuePage({
      keyword: keyword.value || undefined,
      city: city.value || undefined,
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

function reset() {
  keyword.value = ''
  city.value = ''
  reload()
}

async function offline(row) {
  try {
    await ElMessageBox.confirm(
      `确定强制下线「${row.venueName}」吗？下线后该门店及其项目对用户不可见，已产生的订单不受影响。`,
      '强制下线',
      { type: 'warning', confirmButtonText: '确认下线' }
    )
  } catch (e) {
    return
  }
  await adminVenueApi.offlineVenue(row.id)
  ElMessage.success('已下线')
  load()
}

onMounted(load)
</script>
