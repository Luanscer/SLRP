<template>
  <div>
    <div class="panel">
      <div class="toolbar">
        <el-input
          v-model="keyword"
          placeholder="项目名称关键词"
          clearable
          style="width: 240px"
          @keyup.enter="reload"
          @clear="reload"
        />
        <el-select v-model="categoryId" placeholder="全部品类" clearable style="width: 150px" @change="reload">
          <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
        </el-select>
        <el-button type="primary" @click="reload">查询</el-button>
        <el-button @click="reset">重置</el-button>
        <span class="spacer" />
        <span class="muted form-tip">含已下架项目</span>
      </div>

      <el-table v-loading="loading" :data="rows" empty-text="没有匹配的项目">
        <el-table-column label="项目" min-width="260">
          <template #default="{ row }">
            <div style="display: flex; gap: 10px; align-items: center">
              <img v-if="row.coverImage" :src="coverUrl(row.coverImage, row.title)" class="thumb" alt="" />
              <div v-else class="cover-ph">项目</div>
              <div style="min-width: 0">
                <div class="ellipsis" style="font-weight: 600">{{ row.title }}</div>
                <div class="muted ellipsis" style="font-size: 12px">
                  {{ row.venueName }} · {{ row.categoryName }}
                </div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="价格" width="110" align="right">
          <template #default="{ row }"><span class="price">¥{{ money(row.price) }}</span></template>
        </el-table-column>
        <el-table-column label="时长" width="90" align="center">
          <template #default="{ row }">{{ row.durationMinutes }} 分</template>
        </el-table-column>
        <el-table-column prop="soldCount" label="已售" width="80" align="center" />
        <el-table-column label="评分" width="85" align="center">
          <template #default="{ row }">{{ row.rating || '-' }}</template>
        </el-table-column>
        <el-table-column label="退改规则" min-width="200">
          <template #default="{ row }">
            <span class="muted" style="font-size: 12px">{{ row.refundRuleText || '按平台默认' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="95" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
              {{ row.status === 1 ? '已上架' : '已下架' }}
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
              强制下架
            </el-button>
            <span v-else class="muted" style="font-size: 12px">已下架</span>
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
import { adminVenueApi, categoryApi } from '@/api'
import { money, coverUrl } from '@/utils/format'

const loading = ref(false)
const rows = ref([])
const total = ref(0)
const keyword = ref('')
const categoryId = ref(null)
const categories = ref([])
const pageNum = ref(1)
const pageSize = ref(10)

async function load() {
  loading.value = true
  try {
    const page = await adminVenueApi.activityPage({
      keyword: keyword.value || undefined,
      categoryId: categoryId.value || undefined,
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
  categoryId.value = null
  reload()
}

async function offline(row) {
  try {
    await ElMessageBox.confirm(
      `确定强制下架「${row.title}」吗？下架后用户无法再看到该项目，已有订单不受影响。`,
      '强制下架',
      { type: 'warning', confirmButtonText: '确认下架' }
    )
  } catch (e) {
    return
  }
  await adminVenueApi.offlineActivity(row.id)
  ElMessage.success('已下架')
  load()
}

onMounted(async () => {
  try {
    categories.value = (await categoryApi.list({})) || []
  } catch (e) {
    categories.value = []
  }
  load()
})
</script>
