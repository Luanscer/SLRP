<template>
  <div class="page">
    <div class="head">
      <h1>我的评价</h1>
      <p class="muted">共 {{ list.length }} 条评价</p>
    </div>

    <div v-loading="loading" class="list-wrap">
      <template v-if="list.length">
        <div v-for="r in list" :key="r.id" class="review-card">
          <div class="r-head">
            <div class="r-activity">
              <router-link :to="`/activity/${r.activityId}`" class="r-title ellipsis">
                {{ r.activityTitle || `项目 #${r.activityId}` }}
              </router-link>
              <span class="muted r-meta">
                {{ r.sessionDate }} 参加{{ r.peopleCount ? ` · ${r.peopleCount} 人` : '' }}
              </span>
            </div>
            <div class="r-tags">
              <el-tag v-if="r.anonymous" size="small" type="info" effect="plain">匿名</el-tag>
              <el-tag v-if="r.status === 0" size="small" type="danger" effect="plain">已被平台隐藏</el-tag>
            </div>
          </div>

          <div class="r-rate">
            <el-rate :model-value="r.rating" disabled size="small" />
            <span class="muted r-time">{{ fmt(r.createTime) }}</span>
          </div>

          <p class="r-content">{{ r.content }}</p>

          <div v-if="imagesOf(r).length" class="r-images">
            <el-image
              v-for="(img, i) in imagesOf(r)"
              :key="i"
              :src="img"
              :preview-src-list="imagesOf(r)"
              :initial-index="i"
              fit="cover"
              class="r-image"
              preview-teleported
            />
          </div>

          <div v-if="r.reply" class="r-reply">
            <span class="r-reply-label">商家回复：</span>{{ r.reply }}
            <span v-if="r.replyTime" class="muted r-reply-time">{{ fmt(r.replyTime) }}</span>
          </div>

          <div class="r-foot">
            <el-button size="small" text @click="$router.push(`/order/${r.orderId}`)">
              查看订单 →
            </el-button>
          </div>
        </div>
      </template>
      <el-empty v-else-if="!loading" description="还没有写过评价，去体验一次吧">
        <el-button type="primary" @click="$router.push('/activities')">去逛体验项目</el-button>
      </el-empty>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { orderApi } from '@/api'

const loading = ref(false)
const list = ref([])

function fmt(t) {
  return t ? String(t).replace('T', ' ').slice(0, 16) : ''
}

/** 晒图字段按逗号拆分为 URL 数组，空串或 null 返回空数组 */
function imagesOf(r) {
  return (r.images || '')
    .split(',')
    .map((s) => s.trim())
    .filter(Boolean)
}

async function load() {
  loading.value = true
  try {
    const rows = await orderApi.myReviews()
    list.value = Array.isArray(rows) ? rows : rows?.records || []
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.head {
  display: flex;
  align-items: baseline;
  gap: 12px;
  margin-bottom: 14px;
}

.head h1 {
  font-size: 24px;
  margin: 0;
}

.list-wrap {
  min-height: 240px;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.review-card {
  background: var(--card);
  border-radius: var(--radius);
  box-shadow: var(--shadow);
  padding: 18px 20px;
}

.r-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 8px;
}

.r-activity {
  min-width: 0;
  display: flex;
  align-items: baseline;
  gap: 10px;
  flex-wrap: wrap;
}

.r-title {
  font-size: 15px;
  font-weight: 600;
  color: var(--ink);
  max-width: 420px;
}

.r-title:hover {
  color: var(--brand);
}

.r-meta {
  font-size: 12px;
}

.r-tags {
  display: flex;
  gap: 6px;
  flex-shrink: 0;
}

.r-rate {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 8px;
}

.r-time {
  margin-left: auto;
  font-size: 12px;
}

.r-content {
  margin: 0;
  font-size: 14px;
  line-height: 1.7;
  color: var(--ink-2);
  white-space: pre-wrap;
  word-break: break-word;
}

.r-images {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  margin-top: 10px;
}

.r-image {
  width: 84px;
  height: 84px;
  border-radius: 8px;
  cursor: pointer;
}

.r-reply {
  margin-top: 12px;
  padding: 10px 12px;
  background: var(--bg);
  border-radius: 8px;
  font-size: 13px;
  line-height: 1.6;
  color: var(--ink-2);
}

.r-reply-label {
  font-weight: 600;
  color: var(--ink);
}

.r-reply-time {
  margin-left: 8px;
  font-size: 12px;
}

.r-foot {
  display: flex;
  justify-content: flex-end;
  margin-top: 8px;
}
</style>
