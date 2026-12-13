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
        <el-table-column label="用户" width="140">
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
        <el-table-column label="项目 / 门店" min-width="150">
          <template #default="{ row }">
            <div class="ellipsis">{{ row.activityTitle }}</div>
            <div class="muted ellipsis" style="font-size: 12px">门店 ID {{ row.venueId }}</div>
          </template>
        </el-table-column>
        <el-table-column label="评分" width="110">
          <template #default="{ row }">
            <el-rate :model-value="row.rating" disabled size="small" />
          </template>
        </el-table-column>
        <el-table-column label="评价内容" min-width="190">
          <template #default="{ row }">
            <div class="ellipsis-2" :title="row.content">{{ row.content || '（无文字内容）' }}</div>
          </template>
        </el-table-column>
        <el-table-column label="商家回复" min-width="130">
          <template #default="{ row }">
            <span class="muted" style="font-size: 12px">{{ row.reply || '—' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="85" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
              {{ row.status === 1 ? '展示中' : '已隐藏' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="评价时间" width="135">
          <template #default="{ row }">{{ dt(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="140" fixed="right">
          <template #default="{ row }">
            <el-button text type="primary" size="small" @click="openReply(row)">
              {{ row.reply ? '改回复' : '代回复' }}
            </el-button>
            <el-button
              text
              :type="row.status === 1 ? 'danger' : 'success'"
              size="small"
              @click="toggle(row)"
            >
              {{ row.status === 1 ? '隐藏' : '恢复' }}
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

    <el-dialog v-model="dialogVisible" title="平台回复评价" width="520px">
      <div v-if="current" class="quote">
        <div class="quote-head">
          <el-rate :model-value="current.rating" disabled size="small" />
          <span class="muted" style="font-size: 12px; margin-left: 8px">
            {{ current.userNickname }} · 门店 ID {{ current.venueId }}
          </span>
        </div>
        <div class="quote-body">{{ current.content || '（无文字内容）' }}</div>
      </div>
      <el-input
        v-model="replyText"
        type="textarea"
        :rows="4"
        maxlength="500"
        show-word-limit
        placeholder="平台代商家回复，或对统一口径做补充说明……"
        style="margin-top: 12px"
      />
      <div class="muted" style="font-size: 12px; margin-top: 6px">
        平台回复与商家回复共用同一字段，以最后一次提交为准。
      </div>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitReply">提交</el-button>
      </template>
    </el-dialog>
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

const dialogVisible = ref(false)
const submitting = ref(false)
const current = ref(null)
const replyText = ref('')

function openReply(row) {
  current.value = row
  replyText.value = row.reply || ''
  dialogVisible.value = true
}

async function submitReply() {
  const text = (replyText.value || '').trim()
  if (!text) {
    ElMessage.warning('请填写回复内容')
    return
  }
  submitting.value = true
  try {
    await adminOrderApi.replyReview(current.value.id, { reply: text })
    ElMessage.success('回复已发布')
    dialogVisible.value = false
    load()
  } finally {
    submitting.value = false
  }
}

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

.quote {
  background: #f7f8fa;
  border-radius: 8px;
  padding: 12px;
}

.quote-head {
  display: flex;
  align-items: center;
  margin-bottom: 6px;
}

.quote-body {
  font-size: 13px;
  line-height: 1.6;
  color: #1f2329;
}
</style>
