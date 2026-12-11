<template>
  <div class="page">
    <div class="head">
      <h1>体验项目</h1>
      <p class="muted">共 {{ total }} 个可预约项目</p>
    </div>

    <!-- 筛选区 -->
    <div class="card filters">
      <div class="filter-row">
        <span class="label">品类</span>
        <div class="chips">
          <span :class="['chip', { on: !query.categoryId }]" @click="pickCategory(null)">全部</span>
          <span
            v-for="c in categories"
            :key="c.id"
            :class="['chip', { on: query.categoryId === c.id }]"
            @click="pickCategory(c.id)"
          >{{ c.name }}</span>
        </div>
      </div>
      <div class="filter-row">
        <span class="label">价格</span>
        <div class="chips">
          <span
            v-for="p in priceRanges"
            :key="p.label"
            :class="['chip', { on: query.minPrice === p.min && query.maxPrice === p.max }]"
            @click="pickPrice(p)"
          >{{ p.label }}</span>
        </div>
      </div>
      <div class="filter-row">
        <span class="label">排序</span>
        <div class="chips">
          <span
            v-for="s in sorts"
            :key="s.value"
            :class="['chip', { on: query.sortBy === s.value }]"
            @click="pickSort(s.value)"
          >{{ s.label }}</span>
        </div>
        <div class="locate">
          <el-button text :icon="Location" @click="locate">
            {{ here ? '已定位' : '按距离排序' }}
          </el-button>
        </div>
      </div>
    </div>

    <div v-loading="loading" class="list-wrap">
      <div v-if="list.length" class="grid">
        <ActivityCard v-for="a in list" :key="a.id" :activity="a" />
      </div>
      <el-empty v-else-if="!loading" description="没有符合条件的项目，换个条件试试" />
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
import { ref, reactive, onMounted, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Location } from '@element-plus/icons-vue'
import ActivityCard from '@/components/ActivityCard.vue'
import { activityApi, venueApi } from '@/api'

const route = useRoute()
const list = ref([])
const total = ref(0)
const loading = ref(false)
const categories = ref([])
const here = ref(null)

const priceRanges = [
  { label: '不限', min: undefined, max: undefined },
  { label: '100 以下', min: undefined, max: 100 },
  { label: '100-200', min: 100, max: 200 },
  { label: '200-300', min: 200, max: 300 },
  { label: '300 以上', min: 300, max: undefined }
]

const sorts = [
  { label: '综合', value: 'default' },
  { label: '销量', value: 'sales' },
  { label: '评分', value: 'rating' },
  { label: '价格从低到高', value: 'price_asc' },
  { label: '价格从高到低', value: 'price_desc' }
]

const query = reactive({
  pageNum: 1,
  pageSize: 12,
  keyword: undefined,
  categoryId: undefined,
  minPrice: undefined,
  maxPrice: undefined,
  sortBy: 'default',
  latitude: undefined,
  longitude: undefined
})

async function load() {
  loading.value = true
  try {
    const res = await activityApi.page(query)
    list.value = res.records || []
    total.value = res.total || 0
  } finally {
    loading.value = false
  }
}

function pickCategory(id) {
  query.categoryId = id
  query.pageNum = 1
  load()
}

function pickPrice(p) {
  query.minPrice = p.min
  query.maxPrice = p.max
  query.pageNum = 1
  load()
}

function pickSort(v) {
  query.sortBy = v
  query.pageNum = 1
  load()
}

/**
 * 定位：这里用浏览器的定位能力拿真实坐标，失败则退化为不排序。
 * 演示环境如果没有 https/localhost 之外的域名，浏览器会拒绝定位，
 * 所以失败时必须静默降级而不是弹错吓用户。
 */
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
      ElMessage.success('已按距离排序')
    },
    () => ElMessage.warning('定位失败，可手动选择门店查看距离'),
    { timeout: 8000 }
  )
}

onMounted(async () => {
  if (route.query.keyword) query.keyword = route.query.keyword
  if (route.query.categoryId) query.categoryId = Number(route.query.categoryId)
  if (route.query.venueId) query.venueId = Number(route.query.venueId)
  try {
    categories.value = await venueApi.categories()
  } catch (e) {
    /* ignore */
  }
  load()
})

watch(
  () => route.query.keyword,
  (v) => {
    query.keyword = v || undefined
    query.pageNum = 1
    load()
  }
)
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
  padding: 8px 0;
}

.filter-row + .filter-row {
  border-top: 1px dashed var(--line);
}

.label {
  flex-shrink: 0;
  font-size: 13px;
  color: var(--ink-3);
  width: 34px;
}

.chips {
  display: flex;
  flex-wrap: wrap;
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
  transition: all 0.15s;
}

.chip:hover {
  color: var(--brand);
}

.chip.on {
  background: #fff2e8;
  color: var(--brand);
  font-weight: 600;
}

.locate {
  flex-shrink: 0;
}

.grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 18px;
}

.list-wrap {
  min-height: 240px;
}

.pager {
  display: flex;
  justify-content: center;
  margin-top: 28px;
}

@media (max-width: 1000px) {
  .grid {
    grid-template-columns: repeat(2, 1fr);
  }
}
</style>
