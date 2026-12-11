<template>
  <div class="page">
    <div class="head">
      <h1>门店</h1>
      <p class="muted">共 {{ total }} 家门店，全部支持在线预约与到场核销</p>
    </div>

    <div class="card filters">
      <div class="filter-row">
        <span class="label">排序</span>
        <div class="chips">
          <span :class="['chip', { on: query.sortBy === 'default' }]" @click="pickSort('default')">综合</span>
          <span :class="['chip', { on: query.sortBy === 'rating' }]" @click="pickSort('rating')">评分最高</span>
          <span :class="['chip', { on: query.sortBy === 'sales' }]" @click="pickSort('sales')">人气最高</span>
          <span :class="['chip', { on: query.sortBy === 'distance' }]" @click="locate">
            距离最近{{ here ? ' ✓' : '' }}
          </span>
        </div>
        <el-input
          v-model="query.keyword"
          placeholder="搜门店名或地址"
          clearable
          class="kw"
          @keyup.enter="search"
          @clear="search"
        >
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
      </div>
    </div>

    <div v-loading="loading" class="list-wrap">
      <div v-if="list.length" class="venue-list">
        <div
          v-for="v in list"
          :key="v.id"
          class="venue-item"
          @click="$router.push(`/venue/${v.id}`)"
        >
          <div class="v-cover">
            <img :src="coverOf(v)" :alt="v.venueName" loading="lazy" />
          </div>
          <div class="v-main">
            <div class="v-head">
              <h3 class="v-name">{{ v.venueName }}</h3>
              <span v-if="v.distanceText" class="dist">{{ v.distanceText }}</span>
            </div>
            <div class="v-meta">
              <span class="rating">
                <el-icon><StarFilled /></el-icon>
                {{ v.rating ? v.rating.toFixed(1) : '暂无评分' }}
              </span>
              <span class="muted">{{ v.reviewCount || 0 }} 条评价</span>
              <span class="muted">{{ v.activityCount || 0 }} 个项目</span>
              <span class="muted">{{ v.orderCount || 0 }} 单</span>
            </div>
            <div class="v-addr">
              <el-icon><LocationInformation /></el-icon>
              {{ v.city }} {{ v.district }} · {{ v.address }}
            </div>
            <div class="v-hours" v-if="v.businessHours">
              <el-icon><Clock /></el-icon>
              营业时间 {{ v.businessHours }}
            </div>
            <div class="v-tags" v-if="v.facilities && v.facilities.length">
              <span v-for="f in v.facilities.slice(0, 5)" :key="f" class="tag">{{ f }}</span>
            </div>
          </div>
        </div>
      </div>
      <el-empty v-else-if="!loading" description="暂无门店" />
    </div>

    <div v-if="total > query.pageSize" class="pager">
      <el-pagination
        v-model:current-page="query.pageNum"
        :page-size="query.pageSize"
        :total="total"
        layout="prev, pager, next"
        background
        @current-change="load"
      />
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { venueApi } from '@/api'

const list = ref([])
const total = ref(0)
const loading = ref(false)
const here = ref(null)

const query = reactive({
  pageNum: 1,
  pageSize: 10,
  keyword: undefined,
  sortBy: 'default',
  latitude: undefined,
  longitude: undefined
})

async function load() {
  loading.value = true
  try {
    const res = await venueApi.page(query)
    list.value = res.records || []
    total.value = res.total || 0
  } finally {
    loading.value = false
  }
}

function pickSort(v) {
  query.sortBy = v
  query.pageNum = 1
  load()
}

function search() {
  query.pageNum = 1
  load()
}

function locate() {
  if (!navigator.geolocation) {
    ElMessage.warning('当前浏览器不支持定位')
    return
  }
  navigator.geolocation.getCurrentPosition(
    (pos) => {
      here.value = { lat: pos.coords.latitude, lng: pos.coords.longitude }
      query.latitude = here.value.lat
      query.longitude = here.value.lng
      query.sortBy = 'distance'
      query.pageNum = 1
      load()
    },
    () => ElMessage.warning('定位失败'),
    { timeout: 8000 }
  )
}

function coverOf(v) {
  if (v.coverImage && v.coverImage.startsWith('http')) return v.coverImage
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="300" height="220">
    <rect width="300" height="220" fill="#ffe7d6"/>
    <text x="150" y="118" font-size="16" fill="#ff7a45" text-anchor="middle">${(v.venueName || '门店').slice(0, 9)}</text>
  </svg>`
  return 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(svg)
}

onMounted(load)
</script>

<style scoped>
.head {
  margin-bottom: 18px;
}

.head h1 {
  font-size: 24px;
  margin: 0 0 6px;
}

.filters {
  padding: 16px 20px;
  margin-bottom: 20px;
}

.filter-row {
  display: flex;
  align-items: center;
  gap: 14px;
}

.label {
  font-size: 13px;
  color: var(--ink-3);
  width: 34px;
  flex-shrink: 0;
}

.chips {
  display: flex;
  gap: 8px;
  flex: 1;
}

.chip {
  font-size: 13px;
  padding: 5px 14px;
  border-radius: 16px;
  cursor: pointer;
  color: var(--ink-2);
  background: var(--bg);
}

.chip.on {
  background: #fff2e8;
  color: var(--brand);
  font-weight: 600;
}

.kw {
  width: 220px;
  flex-shrink: 0;
}

.venue-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.venue-item {
  display: flex;
  gap: 18px;
  background: var(--card);
  border-radius: var(--radius);
  box-shadow: var(--shadow);
  padding: 16px;
  cursor: pointer;
  transition: box-shadow 0.18s, transform 0.18s;
}

.venue-item:hover {
  box-shadow: var(--shadow-lg);
  transform: translateY(-2px);
}

.v-cover {
  width: 220px;
  height: 150px;
  border-radius: 8px;
  overflow: hidden;
  flex-shrink: 0;
  background: #f2f3f5;
}

.v-cover img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.v-main {
  flex: 1;
  min-width: 0;
}

.v-head {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 8px;
}

.v-name {
  font-size: 17px;
  margin: 0;
}

.dist {
  font-size: 12px;
  color: var(--brand);
  background: #fff2e8;
  padding: 2px 8px;
  border-radius: 10px;
}

.v-meta {
  display: flex;
  align-items: center;
  gap: 14px;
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

.v-addr,
.v-hours {
  font-size: 13px;
  color: var(--ink-2);
  display: flex;
  align-items: center;
  gap: 5px;
  margin-bottom: 6px;
}

.v-tags {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
  margin-top: 8px;
}

.tag {
  font-size: 11px;
  color: var(--ink-3);
  background: var(--bg);
  padding: 2px 8px;
  border-radius: 4px;
}

.list-wrap {
  min-height: 200px;
}

.pager {
  display: flex;
  justify-content: center;
  margin-top: 24px;
}
</style>
