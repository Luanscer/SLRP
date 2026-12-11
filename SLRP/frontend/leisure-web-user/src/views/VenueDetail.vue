<template>
  <div v-loading="loading" class="page">
    <template v-if="venue">
      <div class="hero-card">
        <div class="hero-img">
          <img :src="coverOf(venue)" :alt="venue.venueName" />
        </div>
        <div class="hero-info">
          <h1>{{ venue.venueName }}</h1>
          <div class="meta-line">
            <span class="rating">
              <el-icon><StarFilled /></el-icon>
              {{ venue.rating ? venue.rating.toFixed(1) : '暂无评分' }}
            </span>
            <span class="muted">{{ venue.reviewCount || 0 }} 条评价</span>
            <span class="muted">{{ venue.orderCount || 0 }} 单成交</span>
            <span v-if="venue.merchantName" class="muted">商户：{{ venue.merchantName }}</span>
          </div>
          <div class="info-line">
            <el-icon><LocationInformation /></el-icon>
            {{ venue.city }} {{ venue.district }} · {{ venue.address }}
          </div>
          <div class="info-line" v-if="venue.phone">
            <el-icon><Phone /></el-icon> {{ venue.phone }}
          </div>
          <div class="info-line" v-if="venue.businessHours">
            <el-icon><Clock /></el-icon> 营业时间 {{ venue.businessHours }}
          </div>
          <div class="tags" v-if="venue.facilities && venue.facilities.length">
            <span v-for="f in venue.facilities" :key="f" class="tag">{{ f }}</span>
          </div>
          <p class="desc" v-if="venue.description">{{ venue.description }}</p>
        </div>
      </div>

      <div class="section-title">
        <h2>本店体验项目</h2>
        <span class="muted">{{ activities.length }} 个</span>
      </div>
      <div v-if="activities.length" class="grid">
        <ActivityCard v-for="a in activities" :key="a.id" :activity="a" />
      </div>
      <el-empty v-else description="该门店暂无在售项目" />
    </template>
    <el-empty v-else-if="!loading" description="门店不存在或已下线" />
  </div>
</template>

<script setup>
import { ref, onMounted, watch } from 'vue'
import { useRoute } from 'vue-router'
import ActivityCard from '@/components/ActivityCard.vue'
import { venueApi } from '@/api'

const route = useRoute()
const venue = ref(null)
const activities = ref([])
const loading = ref(false)

function coverOf(v) {
  if (v.coverImage && v.coverImage.startsWith('http')) return v.coverImage
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="520" height="320">
    <rect width="520" height="320" fill="#ffe7d6"/>
    <text x="260" y="170" font-size="22" fill="#ff7a45" text-anchor="middle">${(v.venueName || '门店').slice(0, 10)}</text>
  </svg>`
  return 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(svg)
}

async function load() {
  const id = route.params.venueId
  loading.value = true
  try {
    venue.value = await venueApi.detail(id)
    activities.value = (await venueApi.activities(id)) || []
  } finally {
    loading.value = false
  }
}

onMounted(load)
watch(() => route.params.venueId, load)
</script>

<style scoped>
.hero-card {
  display: flex;
  gap: 24px;
  background: var(--card);
  border-radius: var(--radius);
  box-shadow: var(--shadow);
  padding: 20px;
}

.hero-img {
  width: 380px;
  height: 240px;
  border-radius: 10px;
  overflow: hidden;
  flex-shrink: 0;
  background: #f2f3f5;
}

.hero-img img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.hero-info {
  flex: 1;
  min-width: 0;
}

.hero-info h1 {
  font-size: 24px;
  margin: 0 0 12px;
}

.meta-line {
  display: flex;
  align-items: center;
  gap: 14px;
  font-size: 13px;
  margin-bottom: 14px;
}

.rating {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  color: #ff9500;
  font-weight: 600;
}

.info-line {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  color: var(--ink-2);
  margin-bottom: 8px;
}

.tags {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
  margin: 12px 0;
}

.tag {
  font-size: 11px;
  color: var(--ink-3);
  background: var(--bg);
  padding: 3px 9px;
  border-radius: 4px;
}

.desc {
  font-size: 13px;
  color: var(--ink-3);
  line-height: 1.8;
  margin: 0;
}

.grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 18px;
}

@media (max-width: 1000px) {
  .hero-card {
    flex-direction: column;
  }
  .hero-img {
    width: 100%;
    height: 200px;
  }
  .grid {
    grid-template-columns: repeat(2, 1fr);
  }
}
</style>
