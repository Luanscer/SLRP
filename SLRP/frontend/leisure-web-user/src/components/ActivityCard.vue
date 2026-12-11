<template>
  <div class="activity-card" @click="go">
    <div class="cover">
      <img :src="resolveImage(activity.coverImage)" :alt="activity.title" loading="lazy" />
      <span v-if="activity.nextSessionText" class="badge">{{ activity.nextSessionText }}</span>
      <span v-if="activity.status === 0" class="badge off">已下架</span>
    </div>
    <div class="body">
      <div class="title ellipsis">{{ activity.title }}</div>
      <div class="sub ellipsis">{{ activity.subtitle || activity.venueName }}</div>
      <div class="meta">
        <span class="rating">
          <el-icon><StarFilled /></el-icon>
          {{ activity.rating ? activity.rating.toFixed(1) : '暂无' }}
        </span>
        <span class="muted">已售 {{ activity.soldCount || 0 }}</span>
      </div>
      <div class="foot">
        <span class="price">
          <small>¥</small>{{ formatMoney(activity.price) }}
        </span>
        <span v-if="activity.originalPrice" class="origin">¥{{ formatMoney(activity.originalPrice) }}</span>
        <span class="dur muted">{{ activity.durationMinutes }} 分钟</span>
      </div>
    </div>
  </div>
</template>

<script setup>
import { useRouter } from 'vue-router'

const props = defineProps({
  activity: { type: Object, required: true }
})

const router = useRouter()

function go() {
  router.push(`/activity/${props.activity.id}`)
}

function formatMoney(v) {
  if (v === null || v === undefined) return '0'
  return Number(v).toFixed(0)
}

/** 后端只在演示数据里存了外链图；为空时给一个纯色占位，避免裂图 */
function resolveImage(url) {
  if (url && url.startsWith('http')) return url
  return placeholder(props.activity.categoryId)
}

function placeholder(seed = 1) {
  const colors = ['ff9f45', 'ffb27a', 'f7876f', 'ffc069', 'd4a373', 'e8a87c']
  const c = colors[(seed || 0) % colors.length]
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="400" height="260">
    <rect width="400" height="260" fill="#${c}"/>
    <text x="200" y="140" font-size="20" fill="#ffffff" text-anchor="middle" opacity="0.85">闲时预约</text>
  </svg>`
  return 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(svg)
}
</script>

<style scoped>
.activity-card {
  background: var(--card);
  border-radius: var(--radius);
  overflow: hidden;
  box-shadow: var(--shadow);
  cursor: pointer;
  transition: transform 0.18s, box-shadow 0.18s;
}

.activity-card:hover {
  transform: translateY(-3px);
  box-shadow: var(--shadow-lg);
}

.cover {
  position: relative;
  aspect-ratio: 400 / 240;
  background: #f2f3f5;
}

.cover img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.badge {
  position: absolute;
  left: 10px;
  bottom: 10px;
  background: rgba(0, 0, 0, 0.6);
  color: #fff;
  font-size: 12px;
  padding: 3px 8px;
  border-radius: 4px;
  max-width: 85%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.badge.off {
  left: auto;
  right: 10px;
  background: #86909c;
}

.body {
  padding: 14px 16px 16px;
}

.title {
  font-size: 15px;
  font-weight: 600;
  margin-bottom: 4px;
}

.sub {
  font-size: 12px;
  color: var(--ink-3);
  margin-bottom: 10px;
  min-height: 17px;
}

.meta {
  display: flex;
  align-items: center;
  gap: 12px;
  font-size: 12px;
  margin-bottom: 10px;
}

.rating {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  color: #ff9500;
  font-weight: 600;
}

.foot {
  display: flex;
  align-items: baseline;
  gap: 6px;
}

.origin {
  font-size: 12px;
  color: var(--ink-3);
  text-decoration: line-through;
}

.dur {
  margin-left: auto;
}
</style>
