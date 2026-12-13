<template>
  <div>
    <div class="panel">
      <div class="toolbar">
        <el-radio-group v-model="replied" @change="reload">
          <el-radio-button :value="undefined">全部</el-radio-button>
          <el-radio-button :value="false">待回复</el-radio-button>
          <el-radio-button :value="true">已回复</el-radio-button>
        </el-radio-group>
        <el-select
          v-model="activityId"
          placeholder="全部项目"
          clearable
          style="width: 220px; margin-left: 12px"
          @change="reload"
        >
          <el-option
            v-for="a in activities"
            :key="a.id"
            :label="a.title"
            :value="a.id"
          />
        </el-select>
        <span class="spacer" />
        <el-tag :type="pendingCount > 0 ? 'warning' : 'success'" effect="light">
          {{ pendingCount > 0 ? `待回复 ${pendingCount} 条` : '全部已回复' }}
        </el-tag>
      </div>

      <el-table v-loading="loading" :data="rows" empty-text="暂无评价">
        <el-table-column label="用户" width="150">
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

        <el-table-column label="项目" min-width="150">
          <template #default="{ row }">
            <div class="ellipsis">{{ row.activityTitle || '项目 #' + row.activityId }}</div>
            <div class="muted" style="font-size: 12px">
              {{ d(row.sessionDate) }} {{ row.startTime || '' }}
            </div>
          </template>
        </el-table-column>

        <el-table-column label="评分" width="120">
          <template #default="{ row }">
            <el-rate :model-value="row.rating" disabled size="small" />
          </template>
        </el-table-column>

        <el-table-column label="评价内容" min-width="240">
          <template #default="{ row }">
            <div class="ellipsis-2" :title="row.content">{{ row.content || '（无文字内容）' }}</div>
          </template>
        </el-table-column>

        <el-table-column label="我的回复" min-width="200">
          <template #default="{ row }">
            <div v-if="row.reply" class="reply-box">
              <div class="ellipsis-2">{{ row.reply }}</div>
              <div class="muted" style="font-size: 12px; margin-top: 2px">
                {{ dt(row.replyTime) }}
              </div>
            </div>
            <span v-else class="muted" style="font-size: 12px">尚未回复</span>
          </template>
        </el-table-column>

        <el-table-column label="时间" width="145">
          <template #default="{ row }">{{ dt(row.createTime) }}</template>
        </el-table-column>

        <el-table-column label="操作" width="100" fixed="right">
          <template #default="{ row }">
            <el-button text type="primary" size="small" @click="openReply(row)">
              {{ row.reply ? '修改回复' : '回复' }}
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

    <el-dialog v-model="dialogVisible" title="回复评价" width="520px">
      <div v-if="current" class="quote">
        <div class="quote-head">
          <el-rate :model-value="current.rating" disabled size="small" />
          <span class="muted" style="font-size: 12px; margin-left: 8px">
            {{ current.userNickname }} · {{ dt(current.createTime) }}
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
        placeholder="感谢您的评价，我们会继续努力……"
        style="margin-top: 12px"
      />
      <div class="muted" style="font-size: 12px; margin-top: 6px">
        回复会展示在项目详情页的该条评价下方，用户可见。
      </div>

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submit">提交回复</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { merchantReviewApi, merchantActivityApi } from '@/api'
import { dt, d } from '@/utils/format'

const loading = ref(false)
const rows = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const replied = ref(undefined)
const activityId = ref(undefined)
const activities = ref([])
const pendingCount = ref(0)

const dialogVisible = ref(false)
const submitting = ref(false)
const current = ref(null)
const replyText = ref('')

async function load() {
  loading.value = true
  try {
    const page = await merchantReviewApi.page({
      activityId: activityId.value,
      replied: replied.value,
      pageNum: pageNum.value,
      pageSize: pageSize.value
    })
    rows.value = (page && page.records) || []
    total.value = (page && page.total) || 0
  } finally {
    loading.value = false
  }
  refreshPending()
}

async function refreshPending() {
  try {
    pendingCount.value = (await merchantReviewApi.pendingCount()) || 0
  } catch (e) {
    pendingCount.value = 0
  }
}

async function loadActivities() {
  try {
    const list = await merchantActivityApi.list({})
    activities.value = list || []
  } catch (e) {
    activities.value = []
  }
}

function reload() {
  pageNum.value = 1
  load()
}

function openReply(row) {
  current.value = row
  replyText.value = row.reply || ''
  dialogVisible.value = true
}

async function submit() {
  const text = (replyText.value || '').trim()
  if (!text) {
    ElMessage.warning('请填写回复内容')
    return
  }
  submitting.value = true
  try {
    await merchantReviewApi.reply(current.value.id, { reply: text })
    ElMessage.success('回复已发布')
    dialogVisible.value = false
    load()
  } finally {
    submitting.value = false
  }
}

onMounted(() => {
  loadActivities()
  load()
})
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

.reply-box {
  background: #f7f8fa;
  border-left: 3px solid #ff7a45;
  border-radius: 4px;
  padding: 6px 8px;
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
