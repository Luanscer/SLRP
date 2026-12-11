<template>
  <div>
    <div class="panel">
      <div class="toolbar">
        <el-radio-group v-model="status" @change="reload">
          <el-radio-button :value="undefined">全部</el-radio-button>
          <el-radio-button :value="1">展示中</el-radio-button>
          <el-radio-button :value="0">已隐藏</el-radio-button>
        </el-radio-group>
        <span class="spacer" />
        <span class="muted form-tip">隐藏后的评价对用户不可见，但不会删除数据</span>
      </div>

      <el-table v-loading="loading" :data="rows" empty-text="暂无评价">
        <el-table-column label="用户" width="160">
          <template #default="{ row }">
            <div style="display: flex; align-items: center; gap: 8px">
              <el-avatar :size="28" :src="row.userAvatar || ''">
                {{ (row.userNickname || '匿').slice(0, 1) }}
              </el-avatar>
              <div style="min-width: 0">
                <div class="ellipsis" style="font-size: 13px">{{ row.userNickname }}</div>
                <el-tag v-if="row.anonymous" size="small" type="info">匿名</el-tag>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="项目 / 门店" min-width="170">
          <template #default="{ row }">
            <div class="ellipsis">{{ row.activityTitle }}</div>
            <div class="muted ellipsis" style="font-size: 12px">门店 ID {{ row.venueId }}</div>
          </template>
        </el-table-column>
        <el-table-column label="评分" width="140">
          <template #default="{ row }">
            <el-rate :model-value="row.rating" disabled size="small" />
          </template>
        </el-table-column>
        <el-table-column label="评价内容" min-width="240">
          <template #default="{ row }">
            <div class="ellipsis-2" :title="row.content">{{ row.content || '（无文字内容）' }}</div>
          </template>
        </el-table-column>
        <el-table-column label="商家回复" min-width="150">
          <template #default="{ row }">
            <span class="muted" style="font-size: 12px">{{ row.reply || '—' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="95" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
              {{ row.status === 1 ? '展示中' : '已隐藏' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="评价时间" width="150">
          <template #default="{ row }">{{ dt(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="110" fixed="right">
          <template #default="{ row }">
            <el-button
              text
              :type="row.status === 1 ? 'danger' : 'success'"
              size="small"
              @click="toggle(row)"
            >
              {{ row.status === 1 ? '隐藏' : '恢复展示' }}
            </el-button>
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
import { dt } from '@/utils/format'

const loading = ref(false)
const rows = ref([])
const total = ref(0)
const status = ref(1)
const pageNum = ref(1)
const pageSize = ref(10)

async function load() {
  loading.value = true
  try {
    const page = await adminOrderApi.reviewPage({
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

async function toggle(row) {
  const next = row.status === 1 ? 0 : 1
  if (next === 0) {
    try {
      await ElMessageBox.confirm(
        '确定隐藏该评价吗？隐藏后用户端不再展示，但数据保留。',
        '隐藏评价',
        { type: 'warning' }
      )
    } catch (e) {
      return
    }
  }
  await adminOrderApi.changeReviewStatus(row.id, next)
  ElMessage.success(next === 1 ? '已恢复展示' : '已隐藏')
  load()
}

onMounted(load)
</script>

<style scoped>
.ellipsis-2 {
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  font-size: 13px;
  line-height: 1.5;
}
</style>
