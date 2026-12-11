<template>
  <div class="page">
    <!-- 主视觉 -->
    <section class="hero">
      <div class="hero-text">
        <h1>把周末，交给一场好体验</h1>
        <p>剧本杀 · 密室逃脱 · 桌游 · 手作陶艺 · 烘焙 · 射箭</p>
        <div class="hero-actions">
          <el-button type="primary" size="large" round @click="$router.push('/activities')">
            立即预约
          </el-button>
          <el-button size="large" round @click="$router.push('/venues')">看看门店</el-button>
        </div>
      </div>
    </section>

    <!-- 品类 -->
    <section>
      <div class="section-title">
        <h2>按品类逛</h2>
      </div>
      <div class="cats">
        <div
          v-for="c in categories"
          :key="c.id"
          class="cat"
          @click="$router.push({ path: '/activities', query: { categoryId: c.id } })"
        >
          <span class="cat-icon">{{ iconOf(c.name) }}</span>
          <span class="cat-name">{{ c.name }}</span>
        </div>
      </div>
    </section>

    <!-- 热门项目 -->
    <section v-loading="loading">
      <div class="section-title">
        <h2>热门体验</h2>
        <span class="more" @click="$router.push('/activities')">全部项目 ›</span>
      </div>
      <div v-if="activities.length" class="grid">
        <ActivityCard v-for="a in activities" :key="a.id" :activity="a" />
      </div>
      <el-empty v-else description="暂无项目数据，请先执行 sql/04-init-data.sql" />
    </section>

    <!-- 推荐门店 -->
    <section v-loading="loadingVenues">
      <div class="section-title">
        <h2>附近门店</h2>
        <span class="more" @click="$router.push('/venues')">全部门店 ›</span>
      </div>
      <div class="venue-row">
        <div
          v-for="v in venues"
          :key="v.id"
          class="venue-card"
          @click="$router.push(`/venue/${v.id}`)"
        >
          <div class="v-cover" :style="{ backgroundImage: `url(${coverOf(v)})` }">
            <span class="v-rating">★ {{ v.rating ? v.rating.toFixed(1) : '—' }}</span>
          </div>
          <div class="v-body">
            <div class="v-name ellipsis">{{ v.venueName }}</div>
            <div class="v-addr ellipsis">{{ v.district || v.city }} · {{ v.address }}</div>
            <div class="v-foot">
              <span class="muted">{{ v.activityCount || 0 }} 个项目</span>
              <span v-if="v.distanceText" class="muted">{{ v.distanceText }}</span>
            </div>
          </div>
        </div>
      </div>
    </section>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import ActivityCard from '@/components/ActivityCard.vue'
import { venueApi, activityApi } from '@/api'

const categories = ref([])
const activities = ref([])
const venues = ref([])
const loading = ref(false)
const loadingVenues = ref(false)

const ICONS = {
  剧本杀: '🎭',
  密室逃脱: '🚪',
  桌游: '🎲',
  手作陶艺: '🏺',
  烘焙: '🥐',
  射箭: '🏹'
}

function iconOf(name) {
  return ICONS[name] || '✨'
}

function coverOf(v) {
  if (v.coverImage && v.coverImage.startsWith('http')) return v.coverImage
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="360" height="200">
    <rect width="360" height="200" fill="#ffe7d6"/>
    <text x="180" y="112" font-size="18" fill="#ff7a45" text-anchor="middle" opacity="0.9">${(v.venueName || '门店').slice(0, 8)}</text>
  </svg>`
  return 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(svg)
}

async function loadCategories() {
  try {
    categories.value = await venueApi.categories()
  } catch (e) {
    /* 首页品类失败不阻塞主内容 */
  }
}

async function loadActivities() {
  loading.value = true
  try {
    const res = await activityApi.page({ pageNum: 1, pageSize: 8, sortBy: 'sales' })
    activities.value = res.records || []
  } finally {
    loading.value = false
  }
}

async function loadVenues() {
  loadingVenues.value = true
  try {
    const res = await venueApi.page({ pageNum: 1, pageSize: 4 })
    venues.value = res.records || []
  } finally {
    loadingVenues.value = false
  }
}

onMounted(() => {
  loadCategories()
  loadActivities()
  loadVenues()
})
</script>

<style scoped>
.hero {
  border-radius: 18px;
  padding: 56px 48px;
  background: linear-gradient(120deg, #ff9f45 0%, #ff7a45 45%, #f7685b 100%);
  color: #fff;
  position: relative;
  overflow: hidden;
}

.hero::after {
  content: '';
  position: absolute;
  right: -80px;
  top: -80px;
  width: 320px;
  height: 320px;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.12);
}

.hero-text {
  position: relative;
  z-index: 1;
}

.hero h1 {
  font-size: 34px;
  margin: 0 0 12px;
  letter-spacing: 1px;
}

.hero p {
  margin: 0 0 26px;
  opacity: 0.92;
  font-size: 15px;
}

.hero-actions {
  display: flex;
  gap: 12px;
}

.cats {
  display: grid;
  grid-template-columns: repeat(6, 1fr);
  gap: 12px;
}

.cat {
  background: var(--card);
  border-radius: var(--radius);
  padding: 20px 8px;
  text-align: center;
  cursor: pointer;
  box-shadow: var(--shadow);
  transition: transform 0.16s, color 0.16s;
}

.cat:hover {
  transform: translateY(-3px);
  color: var(--brand);
}

.cat-icon {
  display: block;
  font-size: 26px;
  margin-bottom: 8px;
}

.cat-name {
  font-size: 14px;
}

.grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 18px;
}

.venue-row {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 18px;
}

.venue-card {
  background: var(--card);
  border-radius: var(--radius);
  overflow: hidden;
  box-shadow: var(--shadow);
  cursor: pointer;
  transition: transform 0.18s, box-shadow 0.18s;
}

.venue-card:hover {
  transform: translateY(-3px);
  box-shadow: var(--shadow-lg);
}

.v-cover {
  height: 116px;
  background-size: cover;
  background-position: center;
  position: relative;
}

.v-rating {
  position: absolute;
  right: 8px;
  bottom: 8px;
  background: rgba(0, 0, 0, 0.55);
  color: #ffd666;
  font-size: 12px;
  padding: 2px 7px;
  border-radius: 4px;
}

.v-body {
  padding: 12px 14px 14px;
}

.v-name {
  font-size: 14px;
  font-weight: 600;
  margin-bottom: 5px;
}

.v-addr {
  font-size: 12px;
  color: var(--ink-3);
  margin-bottom: 8px;
}

.v-foot {
  display: flex;
  justify-content: space-between;
  font-size: 12px;
}

@media (max-width: 1000px) {
  .grid,
  .venue-row {
    grid-template-columns: repeat(2, 1fr);
  }
  .cats {
    grid-template-columns: repeat(3, 1fr);
  }
  .hero {
    padding: 36px 24px;
  }
  .hero h1 {
    font-size: 24px;
  }
}
</style>
