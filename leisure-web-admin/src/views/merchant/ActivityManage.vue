<template>
  <div>
    <div class="panel">
      <div class="toolbar">
        <el-button type="primary" @click="openForm()">新增项目</el-button>
        <el-select v-model="filterStatus" placeholder="全部状态" clearable style="width: 140px" @change="load">
          <el-option label="已上架" :value="1" />
          <el-option label="已下架" :value="2" />
          <el-option label="草稿" :value="0" />
        </el-select>
        <span class="spacer" />
        <el-button text type="primary" @click="$router.push('/merchant/sessions')">去排期</el-button>
      </div>

      <el-table v-loading="loading" :data="rows" empty-text="还没有体验项目">
        <el-table-column label="项目" min-width="220">
          <template #default="{ row }">
            <div style="display: flex; gap: 10px; align-items: center">
              <img v-if="row.coverImage" :src="coverUrl(row.coverImage, row.title)" class="thumb" alt="" />
              <div v-else class="cover-ph">项目</div>
              <div style="min-width: 0">
                <div class="ellipsis" style="font-weight: 600">{{ row.title }}</div>
                <div class="muted ellipsis" style="font-size: 12px">{{ row.subtitle || '—' }}</div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="categoryName" label="品类" width="110" />
        <el-table-column label="价格" width="120" align="right">
          <template #default="{ row }">
            <span class="price">¥{{ money(row.price) }}</span>
            <div class="muted" style="font-size: 12px; text-decoration: line-through" v-if="row.originalPrice">
              ¥{{ money(row.originalPrice) }}
            </div>
          </template>
        </el-table-column>
        <el-table-column label="时长" width="80" align="center">
          <template #default="{ row }">{{ row.durationMinutes }} 分</template>
        </el-table-column>
        <el-table-column label="人数" width="100" align="center">
          <template #default="{ row }">{{ row.minPeople }}-{{ row.maxPeople }}</template>
        </el-table-column>
        <el-table-column prop="soldCount" label="已售" width="80" align="center" />
        <el-table-column label="最近可约" width="140">
          <template #default="{ row }">
            <span class="muted" style="font-size: 12px">{{ row.nextSessionText || '暂无场次' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)" size="small">{{ statusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="190" fixed="right">
          <template #default="{ row }">
            <el-button text type="primary" size="small" @click="openForm(row)">编辑</el-button>
            <el-button
              text
              :type="row.status === 1 ? 'warning' : 'success'"
              size="small"
              @click="toggle(row)"
            >
              {{ row.status === 1 ? '下架' : '上架' }}
            </el-button>
            <el-button
              text
              type="primary"
              size="small"
              @click="$router.push({ path: '/merchant/sessions', query: { activityId: row.id } })"
            >
              排期
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="dialog" :title="form.id ? '编辑项目' : '新增项目'" width="760px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="所属门店" prop="venueId">
              <el-select v-model="form.venueId" placeholder="选择门店" style="width: 100%">
                <el-option v-for="v in venues" :key="v.id" :label="v.venueName" :value="v.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="品类" prop="categoryId">
              <el-select v-model="form.categoryId" placeholder="选择品类" style="width: 100%">
                <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="项目名称" prop="title">
          <el-input v-model="form.title" placeholder="例如《长安十二时辰》沉浸剧本杀" />
        </el-form-item>
        <el-form-item label="一句话副标题">
          <el-input v-model="form.subtitle" placeholder="7 人本 · 唐风实景 · 专业 DM 带本" />
        </el-form-item>
        <el-row :gutter="16">
          <el-col :span="8">
            <el-form-item label="售价" prop="price">
              <el-input v-model="form.price" placeholder="268" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="原价">
              <el-input v-model="form.originalPrice" placeholder="328" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="时长(分钟)" prop="durationMinutes">
              <el-input v-model="form.durationMinutes" placeholder="240" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :span="8">
            <el-form-item label="最少人数">
              <el-input v-model="form.minPeople" placeholder="1" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="最多人数">
              <el-input v-model="form.maxPeople" placeholder="7" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="成团人数">
              <el-input v-model="form.minGroupSize" placeholder="0 表示不拼场" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="项目介绍">
          <el-input v-model="form.description" type="textarea" :rows="3" placeholder="剧情背景、体验流程、注意事项" />
        </el-form-item>
        <el-form-item label="亮点标签">
          <el-input v-model="form.highlights" placeholder="多个用英文逗号分隔，例如 实景搜证,专业DM,含茶点" />
        </el-form-item>
        <el-form-item label="封面图">
          <el-input v-model="form.coverImage" placeholder="图片 URL，留空则显示渐变占位" />
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio :value="1">上架</el-radio>
            <el-radio :value="2">下架</el-radio>
            <el-radio :value="0">草稿</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { merchantActivityApi, merchantVenueApi, categoryApi } from '@/api'
import { money, coverUrl } from '@/utils/format'

const loading = ref(false)
const saving = ref(false)
const dialog = ref(false)
const rows = ref([])
const venues = ref([])
const categories = ref([])
const filterStatus = ref(null)
const formRef = ref(null)

const form = reactive({
  id: null,
  venueId: null,
  categoryId: null,
  title: '',
  subtitle: '',
  coverImage: '',
  images: '',
  description: '',
  highlights: '',
  durationMinutes: 120,
  minPeople: 1,
  maxPeople: 8,
  price: '',
  originalPrice: '',
  minGroupSize: 0,
  status: 1
})

const rules = {
  venueId: [{ required: true, message: '请选择门店', trigger: 'change' }],
  categoryId: [{ required: true, message: '请选择品类', trigger: 'change' }],
  title: [{ required: true, message: '请输入项目名称', trigger: 'blur' }],
  price: [{ required: true, message: '请输入售价', trigger: 'blur' }],
  durationMinutes: [{ required: true, message: '请输入时长', trigger: 'blur' }]
}

function statusText(s) {
  return s === 1 ? '已上架' : s === 2 ? '已下架' : '草稿'
}

function statusType(s) {
  return s === 1 ? 'success' : s === 2 ? 'info' : 'warning'
}

async function load() {
  loading.value = true
  try {
    rows.value = (await merchantActivityApi.list({ status: filterStatus.value })) || []
  } finally {
    loading.value = false
  }
}

async function loadBase() {
  try {
    venues.value = (await merchantVenueApi.list({})) || []
  } catch (e) {
    venues.value = []
  }
  try {
    categories.value = (await categoryApi.list({})) || []
  } catch (e) {
    categories.value = []
  }
}

function openForm(row) {
  if (row) {
    Object.assign(form, {
      id: row.id,
      venueId: row.venueId,
      categoryId: row.categoryId,
      title: row.title,
      subtitle: row.subtitle,
      coverImage: row.coverImage,
      description: row.description,
      highlights: Array.isArray(row.highlights) ? row.highlights.join(',') : row.highlights,
      durationMinutes: row.durationMinutes,
      minPeople: row.minPeople,
      maxPeople: row.maxPeople,
      price: row.price,
      originalPrice: row.originalPrice,
      minGroupSize: row.minGroupSize || 0,
      status: row.status
    })
  } else {
    Object.assign(form, {
      id: null,
      venueId: venues.value.length ? venues.value[0].id : null,
      categoryId: null,
      title: '',
      subtitle: '',
      coverImage: '',
      images: '',
      description: '',
      highlights: '',
      durationMinutes: 120,
      minPeople: 1,
      maxPeople: 8,
      price: '',
      originalPrice: '',
      minGroupSize: 0,
      status: 1
    })
  }
  dialog.value = true
}

async function submit() {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch (e) {
    return
  }
  saving.value = true
  try {
    await merchantActivityApi.save({ ...form })
    ElMessage.success('已保存')
    dialog.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function toggle(row) {
  const next = row.status === 1 ? 2 : 1
  await merchantActivityApi.changeStatus(row.id, next)
  ElMessage.success(next === 1 ? '已上架' : '已下架')
  load()
}

onMounted(() => {
  loadBase()
  load()
})
</script>

