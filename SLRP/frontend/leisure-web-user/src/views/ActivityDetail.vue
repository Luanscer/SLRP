<template>
  <div v-loading="loading" class="page">
    <template v-if="activity">
      <!-- 顶部：图 + 基础信息 -->
      <div class="top">
        <div class="gallery">
          <div class="main-img">
            <img :src="coverOf()" :alt="activity.title" />
          </div>
        </div>

        <div class="info">
          <h1>{{ activity.title }}</h1>
          <p class="sub" v-if="activity.subtitle">{{ activity.subtitle }}</p>

          <div class="rate-line">
            <span class="rating">
              <el-icon><StarFilled /></el-icon>
              {{ activity.rating ? activity.rating.toFixed(1) : '暂无评分' }}
            </span>
            <span class="muted">{{ activity.reviewCount || 0 }} 条评价</span>
            <span class="muted">已售 {{ activity.soldCount || 0 }}</span>
          </div>

          <div class="price-box">
            <span class="price"><small>¥</small>{{ fmt(activity.price) }}</span>
            <span class="unit">/ 人</span>
            <span v-if="activity.originalPrice" class="origin">¥{{ fmt(activity.originalPrice) }}</span>
            <span class="member-tip" v-if="memberDiscount < 1">
              会员 {{ (memberDiscount * 10).toFixed(1) }} 折
            </span>
          </div>

          <el-descriptions :column="1" size="small" class="desc-box">
            <el-descriptions-item label="门店">
              <router-link :to="`/venue/${activity.venueId}`" class="link">
                {{ activity.venueName }}
              </router-link>
            </el-descriptions-item>
            <el-descriptions-item label="地址">
              {{ activity.venueAddress }}
            </el-descriptions-item>
            <el-descriptions-item label="时长">{{ activity.durationMinutes }} 分钟</el-descriptions-item>
            <el-descriptions-item label="人数">
              {{ activity.minPeople }} - {{ activity.maxPeople }} 人
              <span v-if="activity.minGroupSize > 1" class="muted">
                （{{ activity.minGroupSize }} 人成团）
              </span>
            </el-descriptions-item>
            <el-descriptions-item label="退改">
              <span class="refund-text">{{ activity.refundRuleText || '以门店规则为准' }}</span>
            </el-descriptions-item>
          </el-descriptions>

          <div class="ops">
            <el-button
              :type="favorited ? 'warning' : 'default'"
              :icon="Star"
              round
              @click="toggleFavorite"
            >
              {{ favorited ? '已收藏' : '收藏' }}
            </el-button>
            <el-button type="primary" size="large" round @click="scrollToCalendar">
              选场次预约
            </el-button>
          </div>
        </div>
      </div>

      <!-- 亮点 + 介绍 -->
      <div class="card block" v-if="activity.highlights?.length || activity.description">
        <h2 class="block-title">项目介绍</h2>
        <div class="highlights" v-if="activity.highlights?.length">
          <span v-for="h in activity.highlights" :key="h" class="hl">{{ h }}</span>
        </div>
        <p class="desc" v-if="activity.description">{{ activity.description }}</p>
      </div>

      <!-- 场次日历 -->
      <div class="card block" ref="calendarRef">
        <div class="block-head">
          <h2 class="block-title">可预约场次</h2>
          <span class="muted">每场名额有限，先到先得</span>
        </div>

        <div class="cal">
          <div class="dates">
            <div
              v-for="d in dateList"
              :key="d.date"
              :class="['date-item', { on: activeDate === d.date }]"
              @click="activeDate = d.date"
            >
              <span class="d-label">{{ d.label }}</span>
              <span class="d-sub">{{ d.sub }}</span>
              <span class="d-count">{{ d.count }} 场</span>
            </div>
          </div>

          <div class="slots">
            <div v-if="!slotsOfActiveDate.length" class="empty">
              当天暂无可约场次，试试其他日期
            </div>
            <div
              v-for="s in slotsOfActiveDate"
              :key="s.id"
              :class="['slot', { disabled: !s.bookable }]"
              @click="pickSession(s)"
            >
              <div class="slot-time">{{ s.startTime?.slice(0, 5) }} - {{ s.endTime?.slice(0, 5) }}</div>
              <div class="slot-meta">
                <span class="slot-price">¥{{ fmt(s.price) }}</span>
                <span :class="['slot-left', { danger: s.remainingSeats <= 3 }]">
                  {{ s.remainingSeats > 0 ? `剩 ${s.remainingSeats} 位` : '已约满' }}
                </span>
              </div>
              <div class="slot-status" v-if="!s.bookable">{{ s.statusText }}</div>
            </div>
          </div>
        </div>
      </div>

      <!-- 评价 -->
      <div class="card block">
        <div class="block-head">
          <h2 class="block-title">用户评价 ({{ reviewTotal }})</h2>
        </div>
        <div v-if="reviews.length" class="reviews">
          <div v-for="r in reviews" :key="r.id" class="review">
            <el-avatar :size="34" :src="r.userAvatar">{{ (r.userNickname || 'U').slice(0, 1) }}</el-avatar>
            <div class="r-body">
              <div class="r-head">
                <span class="r-name">{{ r.userNickname }}</span>
                <el-rate :model-value="r.rating" disabled size="small" />
                <span class="muted r-time">{{ (r.createTime || '').replace('T', ' ').slice(0, 16) }}</span>
              </div>
              <p class="r-content">{{ r.content }}</p>
              <div v-if="r.reply" class="r-reply">商家回复：{{ r.reply }}</div>
            </div>
          </div>
        </div>
        <el-empty v-else description="还没有评价，来做第一个吧" :image-size="80" />
      </div>
    </template>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Star } from '@element-plus/icons-vue'
import { activityApi, favoriteApi } from '@/api'
import { useUserStore } from '@/stores/user'

const route = useRoute()
const router = useRouter()
const store = useUserStore()

const activity = ref(null)
const loading = ref(false)
const activeDate = ref('')
const favorited = ref(false)
const calendarRef = ref(null)
const reviews = ref([])
const reviewTotal = ref(0)

const memberDiscount = computed(() => store.user?.discount ?? 1)

/** 把后端按日期分组的字典摊平成有序列表，日历只展示有场次的日期 */
const dateList = computed(() => {
  const sessions = activity.value?.sessions || []
  const map = new Map()
  for (const s of sessions) {
    const key = s.sessionDate
    if (!map.has(key)) {
      map.set(key, { date: key, label: s.dateLabel || key, sub: weekdayOf(key), count: 0 })
    }
    map.get(key).count++
  }
  return [...map.values()]
})

const slotsOfActiveDate = computed(() => {
  const sessions = activity.value?.sessions || []
  return sessions.filter((s) => s.sessionDate === activeDate.value)
})

function weekdayOf(dateStr) {
  const d = new Date(dateStr + 'T00:00:00')
  const names = ['周日', '周一', '周二', '周三', '周四', '周五', '周六']
  return names[d.getDay()]
}

function fmt(v) {
  if (v === null || v === undefined) return '0'
  return Number(v).toFixed(0)
}

function coverOf() {
  const a = activity.value
  if (a?.coverImage && a.coverImage.startsWith('http')) return a.coverImage
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="520" height="360">
    <rect width="520" height="360" fill="#ffe7d6"/>
    <text x="260" y="190" font-size="22" fill="#ff7a45" text-anchor="middle">${(a?.title || '体验项目').slice(0, 10)}</text>
  </svg>`
  return 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(svg)
}

async function load() {
  const id = route.params.activityId
  loading.value = true
  try {
    activity.value = await activityApi.detail(id)
    const ds = dateList.value
    activeDate.value = ds.length ? ds[0].date : ''
    if (store.isLogin) {
      try {
        favorited.value = await favoriteApi.status(id)
        await favoriteApi.recordBrowse(id, activity.value.venueId)
      } catch (e) {
        /* 收藏/足迹失败不影响主流程 */
      }
    }
    const rv = await activityApi.reviews(id, { pageNum: 1, pageSize: 5 })
    reviews.value = rv.records || []
    reviewTotal.value = rv.total || 0
  } finally {
    loading.value = false
  }
}

function pickSession(s) {
  if (!s.bookable) {
    ElMessage.warning(s.statusText || '该场次不可预约')
    return
  }
  if (!store.isLogin) {
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return
  }
  router.push(`/booking/${s.id}`)
}

function scrollToCalendar() {
  calendarRef.value?.scrollIntoView({ behavior: 'smooth', block: 'center' })
}

async function toggleFavorite() {
  if (!store.isLogin) {
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return
  }
  favorited.value = await favoriteApi.toggle(activity.value.id)
  ElMessage.success(favorited.value ? '已收藏' : '已取消收藏')
}

onMounted(load)
watch(() => route.params.activityId, load)
</script>

<style scoped>
.top {
  display: flex;
  gap: 26px;
  margin-bottom: 20px;
}

.gallery {
  width: 480px;
  flex-shrink: 0;
}

.main-img {
  width: 100%;
  aspect-ratio: 4 / 3;
  border-radius: var(--radius);
  overflow: hidden;
  background: #f2f3f5;
}

.main-img img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.info {
  flex: 1;
  min-width: 0;
  background: var(--card);
  border-radius: var(--radius);
  box-shadow: var(--shadow);
  padding: 22px 24px;
}

.info h1 {
  font-size: 25px;
  margin: 0 0 8px;
}

.sub {
  color: var(--ink-3);
  font-size: 13px;
  margin: 0 0 12px;
}

.rate-line {
  display: flex;
  align-items: center;
  gap: 14px;
  font-size: 13px;
  margin-bottom: 16px;
}

.rating {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  color: #ff9500;
  font-weight: 600;
}

.price-box {
  display: flex;
  align-items: baseline;
  gap: 8px;
  padding: 14px 16px;
  background: #fff7f2;
  border-radius: 8px;
  margin-bottom: 16px;
}

.price {
  font-size: 28px;
  color: var(--brand);
  font-weight: 700;
}

.price small {
  font-size: 15px;
}

.unit {
  font-size: 13px;
  color: var(--ink-3);
}

.origin {
  font-size: 13px;
  color: var(--ink-3);
  text-decoration: line-through;
}

.member-tip {
  margin-left: auto;
  font-size: 12px;
  color: #fff;
  background: var(--brand);
  padding: 3px 10px;
  border-radius: 12px;
}

.desc-box {
  margin-bottom: 8px;
}

.link {
  color: var(--brand);
}

.refund-text {
  font-size: 12px;
  color: var(--ink-2);
  line-height: 1.6;
}

.ops {
  display: flex;
  gap: 10px;
  margin-top: 16px;
}

.block {
  margin-top: 20px;
}

.block-title {
  font-size: 18px;
  margin: 0 0 14px;
}

.block-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  margin-bottom: 14px;
}

.block-head .block-title {
  margin: 0;
}

.highlights {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}

.hl {
  font-size: 12px;
  color: var(--brand);
  background: #fff2e8;
  padding: 4px 12px;
  border-radius: 14px;
}

.desc {
  font-size: 14px;
  color: var(--ink-2);
  line-height: 1.9;
  margin: 0;
  white-space: pre-wrap;
}

.cal {
  display: flex;
  gap: 18px;
}

.dates {
  width: 132px;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  gap: 8px;
  max-height: 380px;
  overflow-y: auto;
}

.date-item {
  padding: 10px 12px;
  border-radius: 8px;
  border: 1px solid var(--line);
  cursor: pointer;
  display: flex;
  flex-direction: column;
  gap: 2px;
  transition: all 0.15s;
}

.date-item:hover {
  border-color: var(--brand);
}

.date-item.on {
  background: var(--brand);
  border-color: var(--brand);
  color: #fff;
}

.d-label {
  font-size: 13px;
  font-weight: 600;
}

.d-sub {
  font-size: 11px;
  opacity: 0.75;
}

.d-count {
  font-size: 11px;
  opacity: 0.75;
}

.slots {
  flex: 1;
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(160px, 1fr));
  gap: 12px;
  align-content: start;
}

.slot {
  border: 1px solid var(--line);
  border-radius: 10px;
  padding: 14px;
  cursor: pointer;
  transition: all 0.15s;
  position: relative;
}

.slot:hover:not(.disabled) {
  border-color: var(--brand);
  box-shadow: 0 4px 14px rgba(255, 122, 69, 0.15);
}

.slot.disabled {
  background: #fafafa;
  cursor: not-allowed;
  opacity: 0.65;
}

.slot-time {
  font-size: 15px;
  font-weight: 600;
  margin-bottom: 8px;
}

.slot-meta {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
}

.slot-price {
  color: var(--brand);
  font-weight: 600;
  font-size: 15px;
}

.slot-left {
  font-size: 12px;
  color: var(--ink-3);
}

.slot-left.danger {
  color: #f5222d;
  font-weight: 600;
}

.slot-status {
  position: absolute;
  top: 10px;
  right: 10px;
  font-size: 11px;
  color: var(--ink-3);
  background: var(--bg);
  padding: 1px 6px;
  border-radius: 4px;
}

.empty {
  grid-column: 1 / -1;
  text-align: center;
  color: var(--ink-3);
  font-size: 13px;
  padding: 40px 0;
}

.reviews {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.review {
  display: flex;
  gap: 12px;
}

.r-body {
  flex: 1;
  min-width: 0;
}

.r-head {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 6px;
}

.r-name {
  font-size: 13px;
  font-weight: 600;
}

.r-time {
  margin-left: auto;
}

.r-content {
  font-size: 13px;
  color: var(--ink-2);
  line-height: 1.7;
  margin: 0;
}

.r-reply {
  margin-top: 8px;
  font-size: 12px;
  color: var(--ink-3);
  background: var(--bg);
  padding: 8px 12px;
  border-radius: 6px;
}

@media (max-width: 1000px) {
  .top {
    flex-direction: column;
  }
  .gallery {
    width: 100%;
  }
  .cal {
    flex-direction: column;
  }
  .dates {
    width: 100%;
    flex-direction: row;
    overflow-x: auto;
  }
}
</style>
