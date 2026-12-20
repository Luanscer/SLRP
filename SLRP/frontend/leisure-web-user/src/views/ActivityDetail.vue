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

      <!-- 场次日历（37 格：前天 ~ 今天+34） -->
      <div class="card block" ref="calendarRef">
        <div class="block-head">
          <div>
            <h2 class="block-title">选择日期</h2>
            <span class="muted"
              >可预约今天起 {{ bookingWindowDays }} 天内的场次；更早的日期可查看不可预约</span
            >
          </div>
          <el-button link type="primary" :icon="Calendar" @click="openOverview">
            日历
          </el-button>
        </div>

        <div class="dates-wrap">
          <button class="strip-nav" type="button" aria-label="向左滚动" @click="scrollStrip(-1)">‹</button>
          <div class="dates" ref="datesRef">
            <div
              v-for="d in calendar"
              :key="d.date"
              :data-date="d.date"
              :class="['date-item', d.dayType.toLowerCase(), { on: activeDate === d.date }]"
              @click="selectDay(d)"
            >
              <span class="d-label">{{ stripLabel(d) }}</span>
              <span class="d-sub">{{ d.weekday }}</span>
              <span class="d-count">
                <template v-if="d.dayType === 'ONSALE'">
                  <template v-if="d.priceFrom !== null && d.priceFrom !== undefined">
                    ¥{{ fmt(d.priceFrom) }} 起
                  </template>
                  <template v-else>暂无场次</template>
                </template>
                <template v-else-if="d.dayType === 'PAST'">
                  {{ d.sessionCount ? `${d.sessionCount} 场` : '无场次' }}
                </template>
                <template v-else-if="d.dayType === 'COMING_SOON'">未开售</template>
                <template v-else>----</template>
              </span>
            </div>
          </div>
          <button class="strip-nav" type="button" aria-label="向右滚动" @click="scrollStrip(1)">›</button>
        </div>

        <!-- 选中日期的内容区 -->
        <div class="day-panel">
          <div class="day-title">
            {{ activeDay ? fullDateLabel(activeDay) : '' }}
            <span v-if="activeDay" class="day-type-tag">{{ dayTypeText(activeDay.dayType) }}</span>
          </div>

          <template v-if="activeDay && activeDay.dayType === 'ONSALE'">
            <div v-if="!activeSessions.length" class="empty">当天暂无可约场次，试试其他日期</div>
            <div v-else class="slots">
              <div
                v-for="s in activeSessions"
                :key="s.id"
                :class="['slot', { disabled: !s.bookable }]"
                @click="pickSession(s)"
              >
                <div class="slot-time">
                  {{ s.startTime?.slice(0, 5) }} - {{ s.endTime?.slice(0, 5) }}
                </div>
                <div class="slot-meta">
                  <span class="slot-price">¥{{ fmt(s.price) }}</span>
                  <span :class="['slot-left', { danger: s.remainingSeats <= 3 }]">
                    {{ s.remainingSeats > 0 ? `剩 ${s.remainingSeats} 位` : '已约满' }}
                  </span>
                </div>
                <div class="slot-status" v-if="!s.bookable">{{ s.statusText }}</div>
              </div>
            </div>
          </template>

          <template v-else-if="activeDay && activeDay.dayType === 'PAST'">
            <div v-if="!activeSessions.length" class="empty">当天无场次记录</div>
            <div v-else class="slots">
              <div v-for="s in activeSessions" :key="s.id" class="slot disabled">
                <div class="slot-time">
                  {{ s.startTime?.slice(0, 5) }} - {{ s.endTime?.slice(0, 5) }}
                </div>
                <div class="slot-meta">
                  <span class="slot-price">¥{{ fmt(s.price) }}</span>
                  <span class="slot-left">{{ s.statusText || '已结束' }}</span>
                </div>
              </div>
            </div>
            <p class="panel-tip">历史日期仅供查看，已不可预约。</p>
          </template>

          <template v-else-if="activeDay && activeDay.dayType === 'COMING_SOON'">
            <div class="empty soon">
              该日期尚未开售<br />
              <span class="soon-open">开售时间：{{ fmtOpenTime(activeDay.openTime) }}</span>
              <div class="soon-actions">
                <el-button
                  :type="reminded.has(activeDay.date) ? 'warning' : 'primary'"
                  :plain="reminded.has(activeDay.date)"
                  round
                  @click="toggleReminder"
                >
                  {{ reminded.has(activeDay.date) ? '已设提醒（点击取消）' : '开售提醒' }}
                </el-button>
              </div>
            </div>
          </template>

          <template v-else-if="activeDay && activeDay.dayType === 'UNKNOWN'">
            <div class="empty unknown">
              <span class="dash">----</span><br />
              该日期场次信息暂未开放
            </div>
          </template>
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
              <div v-if="r.images" class="r-rimages">
                <el-image v-for="(img, i) in String(r.images).split(',').filter(Boolean)" :key="i"
                          :src="img.trim()" :preview-src-list="String(r.images).split(',').filter(Boolean).map(s => s.trim())"
                          :initial-index="i" fit="cover" class="r-rimg" preview-teleported />
              </div>
              <div v-if="r.followUp" class="r-follow">
                <span class="r-follow-label">追加评价</span>
                <span v-if="r.followUpTime" class="muted r-time">{{ (r.followUpTime || '').replace('T', ' ').slice(0, 16) }}</span>
                <p class="r-content">{{ r.followUp }}</p>
              </div>
              <span v-if="r.editCount > 0" class="muted r-edited">已修改 {{ r.editCount }} 次</span>
              <div v-if="r.reply" class="r-reply">商家回复：{{ r.reply }}</div>
            </div>
          </div>
        </div>
        <el-empty v-else description="还没有评价，来做第一个吧" :image-size="80" />
      </div>

      <!-- 日历：放大的两月月历，可竖向滚动切换月份 -->
      <el-dialog
        v-model="overviewVisible"
        title="日历"
        width="760px"
        top="5vh"
        class="overview-dialog"
        @opened="scrollOverviewToActive"
      >
        <div class="ov-legend">
          <span><i class="dot onsale"></i>可预约</span>
          <span><i class="dot coming"></i>未开售</span>
          <span><i class="dot past"></i>已结束（仅查看）</span>
          <span><i class="dot unknown"></i>----（未知）</span>
        </div>
        <div class="ov-scroll" ref="overviewScrollRef">
          <div
            v-for="m in allMonths"
            :key="m.key"
            class="ov-month"
            :data-month="m.key"
          >
            <div class="ov-month-title">{{ m.year }}年{{ m.month }}月</div>
            <div class="ov-week">
              <span v-for="w in weekNames" :key="w">{{ w }}</span>
            </div>
            <div class="ov-grid">
              <span v-for="n in m.lead" :key="'lead' + n" class="ov-cell out"></span>
              <div
                v-for="c in m.cells"
                :key="c.date"
                :class="['ov-cell', c.dayType ? c.dayType.toLowerCase() : 'out', { on: c.date === activeDate }]"
                @click="c.dayType && selectFromOverview(c)"
              >
                <span class="ov-num">{{ c.dayNum }}</span>
                <span v-if="c.dayType" class="ov-info">{{ cellInfo(c) }}</span>
              </div>
            </div>
          </div>
        </div>
      </el-dialog>
    </template>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, watch, nextTick } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Star, Calendar } from '@element-plus/icons-vue'
import { activityApi, favoriteApi, reminderApi } from '@/api'
import { useUserStore } from '@/stores/user'

const route = useRoute()
const router = useRouter()
const store = useUserStore()

const activity = ref(null)
const loading = ref(false)
const activeDate = ref('')
const favorited = ref(false)
const reminded = ref(new Set())
const calendarRef = ref(null)
const datesRef = ref(null)
const overviewVisible = ref(false)
const overviewScrollRef = ref(null)
const reviews = ref([])
const reviewTotal = ref(0)

const bookingWindowDays = 14
const weekNames = ['日', '一', '二', '三', '四', '五', '六']

const memberDiscount = computed(() => store.user?.discount ?? 1)

/** 后端返回的 37 格日历（前天 ~ 今天+34） */
const calendar = computed(() => activity.value?.calendar || [])

const activeDay = computed(() => calendar.value.find((d) => d.date === activeDate.value) || null)
const activeSessions = computed(() => activeDay.value?.sessions || [])

/** 总览涉及的所有月份（覆盖 37 格所在的所有自然月，通常为 2 个） */
const allMonths = computed(() => {
  const days = calendar.value
  if (!days.length) return []
  const byDate = new Map(days.map((d) => [d.date, d]))
  const months = []
  const seen = new Set()
  for (const d of days) {
    const [y, m] = d.date.split('-').map(Number)
    const key = `${y}-${m}`
    if (seen.has(key)) continue
    seen.add(key)
    months.push({ key, year: y, month: m })
  }
  return months.map(({ key, year, month }) => {
    const first = new Date(year, month - 1, 1)
    const lead = first.getDay()
    const daysInMonth = new Date(year, month, 0).getDate()
    const cells = []
    for (let n = 1; n <= daysInMonth; n++) {
      const date = `${year}-${String(month).padStart(2, '0')}-${String(n).padStart(2, '0')}`
      const d = byDate.get(date)
      cells.push({ date, dayNum: n, dayType: d ? d.dayType : null, raw: d || null })
    }
    return { key, year, month, lead, cells }
  })
})

/** 打开「日历」弹窗；每次打开都定位到当前选中日期所在月份 */
function openOverview() {
  overviewVisible.value = true
}

function scrollOverviewToActive() {
  const box = overviewScrollRef.value
  if (!box) return
  const target = activeDate.value
  const el = box.querySelector(`[data-month="${target.slice(0, 7)}"]`)
  if (el) box.scrollTop = el.offsetTop
}

function stripLabel(d) {
  if (['今天', '明天', '后天', '昨天', '前天'].includes(d.dateLabel)) return d.dateLabel
  return d.date.slice(5)
}

function fullDateLabel(d) {
  return `${d.date} ${d.weekday}（${stripLabel(d)}）`
}

function dayTypeText(t) {
  if (t === 'ONSALE') return '可预约'
  if (t === 'PAST') return '已结束'
  if (t === 'COMING_SOON') return '未开售'
  if (t === 'UNKNOWN') return '未知'
  return ''
}

function cellInfo(c) {
  if (c.dayType === 'ONSALE') {
    const price = c.raw?.priceFrom
    return price !== null && price !== undefined ? `¥${fmt(price)}起` : '暂无场次'
  }
  if (c.dayType === 'PAST') return '已结束'
  if (c.dayType === 'COMING_SOON') return '未开售'
  if (c.dayType === 'UNKNOWN') return '----'
  return ''
}

function fmtOpenTime(v) {
  if (!v) return ''
  return v.replace('T', ' ').slice(0, 16)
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
    const list = calendar.value
    const firstOnSale = list.find((d) => d.dayType === 'ONSALE')
    activeDate.value = firstOnSale ? firstOnSale.date : list.length ? list[list.length - 1].date : ''
    await nextTick()
    scrollDateIntoView(activeDate.value)
    if (store.isLogin) {
      try {
        favorited.value = await favoriteApi.status(id)
        await favoriteApi.recordBrowse(id, activity.value.venueId)
      } catch (e) {
        /* 收藏/足迹失败不影响主流程 */
      }
      try {
        const ds = await reminderApi.dates(id)
        reminded.value = new Set(ds || [])
      } catch (e) {
        /* 提醒状态读取失败不影响详情展示 */
      }
    } else {
      reminded.value = new Set()
    }
    const rv = await activityApi.reviews(id, { pageNum: 1, pageSize: 5 })
    reviews.value = rv.records || []
    reviewTotal.value = rv.total || 0
  } finally {
    loading.value = false
  }
}

function selectDay(d) {
  activeDate.value = d.date
  scrollDateIntoView(d.date)
}

async function toggleReminder() {
  if (!store.isLogin) {
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return
  }
  const d = activeDay.value
  if (!d || d.dayType !== 'COMING_SOON') return
  const id = route.params.activityId
  const date = d.date
  try {
    if (reminded.value.has(date)) {
      await reminderApi.cancel(id, date)
      const next = new Set(reminded.value)
      next.delete(date)
      reminded.value = next
      ElMessage.success('已取消开售提醒')
    } else {
      await reminderApi.subscribe(id, date)
      const next = new Set(reminded.value)
      next.add(date)
      reminded.value = next
      ElMessage.success('已设置开售提醒，开售当天会通过站内消息通知你')
    }
  } catch (e) {
    /* 错误已由请求拦截器提示 */
  }
}

function selectFromOverview(c) {
  activeDate.value = c.date
  overviewVisible.value = false
  nextTick(() => scrollDateIntoView(c.date))
}

function scrollDateIntoView(date) {
  const el = datesRef.value?.querySelector(`[data-date="${date}"]`)
  if (el) el.scrollIntoView({ behavior: 'smooth', block: 'nearest', inline: 'center' })
}

function scrollStrip(dir) {
  datesRef.value?.scrollBy({ left: dir * 320, behavior: 'smooth' })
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
  calendarRef.value?.scrollIntoView({ behavior: 'smooth', block: 'start' })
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
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 14px;
}

.block-head .block-title {
  margin-bottom: 4px;
}

.block-head .muted {
  font-size: 12px;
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

/* ---------- 37 格日期条 ---------- */
.dates-wrap {
  display: flex;
  align-items: stretch;
  gap: 6px;
}

.strip-nav {
  flex-shrink: 0;
  width: 26px;
  border: 1px solid var(--line);
  border-radius: 8px;
  background: #fff;
  color: var(--ink-3);
  font-size: 18px;
  cursor: pointer;
}

.strip-nav:hover {
  border-color: var(--brand);
  color: var(--brand);
}

.dates {
  flex: 1;
  display: flex;
  gap: 8px;
  overflow-x: auto;
  padding-bottom: 6px;
  scroll-snap-type: x proximity;
}

.date-item {
  flex: 0 0 88px;
  padding: 8px 6px;
  border-radius: 8px;
  border: 1px solid var(--line);
  cursor: pointer;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 2px;
  transition: all 0.15s;
  scroll-snap-align: center;
  text-align: center;
}

.date-item:hover {
  border-color: var(--brand);
}

.date-item.on {
  background: var(--brand);
  border-color: var(--brand);
  color: #fff;
}

.date-item.past {
  color: var(--ink-3);
  background: #fafafa;
}

.date-item.coming_soon .d-count {
  color: #fa8c16;
}

.date-item.unknown .d-count {
  color: #bfbfbf;
  letter-spacing: 1px;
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
  opacity: 0.85;
  white-space: nowrap;
}

/* 选中日期内容区 */
.day-panel {
  margin-top: 14px;
  border-top: 1px dashed var(--line);
  padding-top: 14px;
}

.day-title {
  font-size: 14px;
  font-weight: 600;
  margin-bottom: 12px;
  display: flex;
  align-items: center;
  gap: 8px;
}

.day-type-tag {
  font-size: 11px;
  font-weight: 400;
  color: var(--ink-3);
  background: var(--bg);
  padding: 1px 8px;
  border-radius: 10px;
}

.slots {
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
  text-align: center;
  color: var(--ink-3);
  font-size: 13px;
  padding: 30px 0;
}

.empty .dash {
  font-size: 20px;
  letter-spacing: 2px;
  color: #bfbfbf;
}

.empty.soon-open {
  color: #fa8c16;
}

.soon-open {
  color: #fa8c16;
  font-size: 12px;
}

.soon-actions {
  margin-top: 12px;
}

.panel-tip {
  margin: 10px 0 0;
  font-size: 12px;
  color: var(--ink-3);
}

/* ---------- 「日历」弹窗：放大的两月月历，竖向滚动 ---------- */
.ov-scroll {
  max-height: 62vh;
  overflow-y: auto;
  scroll-behavior: smooth;
  padding-right: 4px;
}

.ov-legend {
  display: flex;
  flex-wrap: wrap;
  gap: 14px;
  font-size: 12px;
  color: var(--ink-3);
  margin-bottom: 14px;
}

.ov-legend .dot {
  display: inline-block;
  width: 10px;
  height: 10px;
  border-radius: 3px;
  margin-right: 4px;
  vertical-align: -1px;
}

.dot.onsale {
  background: #fff2e8;
  border: 1px solid var(--brand);
}

.dot.coming {
  background: #fffbe6;
  border: 1px solid #fa8c16;
}

.dot.past {
  background: #f5f5f5;
  border: 1px solid #d9d9d9;
}

.dot.unknown {
  background: #fff;
  border: 1px dashed #d9d9d9;
}

.ov-month {
  width: 100%;
  margin-bottom: 18px;
}

.ov-month-title {
  text-align: center;
  font-weight: 600;
  font-size: 15px;
  margin-bottom: 8px;
}

.ov-week {
  display: grid;
  grid-template-columns: repeat(7, 1fr);
  text-align: center;
  font-size: 12px;
  color: var(--ink-3);
  padding: 4px 0;
  border-bottom: 1px solid var(--line);
}

.ov-grid {
  display: grid;
  grid-template-columns: repeat(7, 1fr);
  gap: 4px;
  margin-top: 6px;
}

.ov-cell {
  min-height: 52px;
  border-radius: 6px;
  border: 1px solid transparent;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 2px;
  cursor: pointer;
  padding: 2px 0;
}

.ov-cell.out {
  cursor: default;
  color: #d9d9d9;
}

.ov-cell.onsale {
  background: #fff2e8;
  border-color: #ffd8c2;
}

.ov-cell.onsale:hover {
  border-color: var(--brand);
}

.ov-cell.coming_soon {
  background: #fffbe6;
  border-color: #ffe58f;
}

.ov-cell.past {
  background: #f5f5f5;
  color: #bfbfbf;
}

.ov-cell.unknown {
  background: #fff;
  border: 1px dashed #e5e5e5;
  color: #bfbfbf;
  cursor: default;
}

.ov-cell.on {
  outline: 2px solid var(--brand);
  outline-offset: -2px;
  background: var(--brand);
  color: #fff;
}

.ov-cell.on .ov-info {
  color: #fff;
}

.ov-num {
  font-size: 14px;
  font-weight: 600;
}

.ov-info {
  font-size: 10px;
  color: var(--ink-3);
  white-space: nowrap;
  transform: scale(0.92);
}

.ov-cell.onsale .ov-info {
  color: var(--brand);
}

.ov-cell.coming_soon .ov-info {
  color: #fa8c16;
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

.r-rimages {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
  margin: 8px 0;
}

.r-rimg {
  width: 70px;
  height: 70px;
  border-radius: 6px;
  cursor: pointer;
}

.r-follow {
  margin-top: 8px;
  padding: 8px 12px;
  background: var(--bg);
  border-radius: 6px;
}

.r-follow-label {
  font-size: 12px;
  font-weight: 600;
  color: var(--brand);
  margin-right: 8px;
}

.r-edited {
  display: inline-block;
  margin-top: 4px;
  font-size: 12px;
}

@media (max-width: 1000px) {
  .top {
    flex-direction: column;
  }
  .gallery {
    width: 100%;
  }
  .block-head {
    flex-direction: column;
  }
}
</style>
