<template>
  <div class="page">
    <div class="head">
      <div>
        <h1>消息中心</h1>
        <p class="muted">共 {{ total }} 条消息<span v-if="unread > 0">，{{ unread }} 条未读</span></p>
      </div>
      <el-button :disabled="unread === 0" @click="markAll">全部已读</el-button>
    </div>

    <el-tabs v-model="tab" class="tabs" @tab-change="onTabChange">
      <el-tab-pane label="全部" name="all" />
      <el-tab-pane label="未读" name="unread" />
    </el-tabs>

    <div v-loading="loading" class="list-wrap">
      <template v-if="list.length">
        <div
          v-for="n in list"
          :key="n.id"
          :class="['msg-card', { unread: n.readFlag === 0 }]"
          @click="open(n)"
        >
          <div class="msg-head">
            <div class="msg-title">
              <el-tag v-if="n.type === 'SALE'" size="small" type="warning" effect="plain">开售提醒</el-tag>
              <el-tag v-else size="small" type="info" effect="plain">系统通知</el-tag>
              <span class="t">{{ n.title }}</span>
            </div>
            <span class="time">{{ fmt(n.createTime) }}</span>
          </div>
          <div class="msg-content">{{ n.content }}</div>
          <div v-if="n.readFlag === 0" class="dot">未读</div>
        </div>
        <div class="pager">
          <el-pagination
            background
            layout="prev, pager, next"
            :total="total"
            :page-size="pageSize"
            :current-page="pageNum"
            @current-change="onPage"
          />
        </div>
      </template>
      <el-empty v-else-if="!loading" description="暂无消息" />
    </div>
  </div>
</template>

<script setup>
import { ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { notificationApi } from '@/api'

const router = useRouter()
const list = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = 10
const loading = ref(false)
const tab = ref('all')
const unread = ref(0)

function fmt(t) {
  return t ? String(t).replace('T', ' ').slice(0, 16) : ''
}

async function load() {
  loading.value = true
  try {
    const params = { pageNum: pageNum.value, pageSize }
    if (tab.value === 'unread') params.readFlag = 0
    const r = await notificationApi.page(params)
    list.value = r.records || []
    total.value = r.total || 0
  } finally {
    loading.value = false
  }
  try {
    unread.value = Number(await notificationApi.unreadCount()) || 0
  } catch { /* 忽略 */ }
}

function onTabChange() {
  pageNum.value = 1
  load()
}

function onPage(p) {
  pageNum.value = p
  load()
}

async function open(n) {
  if (n.readFlag === 0) {
    try {
      await notificationApi.markRead(n.id)
      n.readFlag = 1
      unread.value = Math.max(0, unread.value - 1)
    } catch { /* 忽略 */ }
  }
  if (n.link) router.push(n.link)
}

async function markAll() {
  try {
    await notificationApi.markAllRead()
    ElMessage.success('已全部标记为已读')
    load()
  } catch { /* 错误已由拦截器提示 */ }
}

watch(() => tab.value, () => {}, { immediate: true })
load()
</script>

<style scoped>
.page {
  max-width: 900px;
  margin: 0 auto;
  padding: 28px 16px 60px;
}

.head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}

.head h1 {
  margin: 0 0 6px;
  font-size: 24px;
}

.muted {
  margin: 0;
  color: var(--ink-3);
  font-size: 13px;
}

.tabs {
  margin-bottom: 8px;
}

.msg-card {
  position: relative;
  padding: 14px 18px;
  margin-bottom: 10px;
  background: #fff;
  border: 1px solid var(--line);
  border-radius: 12px;
  cursor: pointer;
  transition: box-shadow 0.15s;
}

.msg-card:hover {
  box-shadow: 0 4px 16px rgba(0, 0, 0, 0.06);
}

.msg-card.unread {
  border-left: 3px solid var(--brand);
}

.msg-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 6px;
}

.msg-title {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.msg-title .t {
  font-weight: 600;
  font-size: 14px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.time {
  color: var(--ink-3);
  font-size: 12px;
  flex-shrink: 0;
}

.msg-content {
  color: var(--ink-2);
  font-size: 13px;
  line-height: 1.6;
}

.dot {
  position: absolute;
  top: 14px;
  left: 6px;
  font-size: 10px;
  color: transparent;
}

.pager {
  display: flex;
  justify-content: center;
  padding: 12px 0;
}
</style>
