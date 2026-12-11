<template>
  <div>
    <div class="panel">
      <div class="toolbar">
        <el-button type="primary" @click="openForm()">新增门店</el-button>
        <el-select v-model="filterStatus" placeholder="全部状态" clearable style="width: 140px" @change="load">
          <el-option label="营业中" :value="1" />
          <el-option label="已下线" :value="0" />
        </el-select>
        <span class="spacer" />
        <span class="muted form-tip">门店是对外展示的载体，项目与场次都挂在门店下</span>
      </div>

      <el-table v-loading="loading" :data="rows" empty-text="还没有门店，先新增一家吧">
        <el-table-column label="门店" min-width="240">
          <template #default="{ row }">
            <div style="display: flex; gap: 10px; align-items: center">
              <img v-if="row.coverImage" :src="coverUrl(row.coverImage, row.venueName)" class="thumb" alt="" />
              <div v-else class="cover-ph">门店</div>
              <div style="min-width: 0">
                <div class="ellipsis" style="font-weight: 600">{{ row.venueName }}</div>
                <div class="muted ellipsis" style="font-size: 12px">{{ row.address }}</div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="city" label="城市" width="90" />
        <el-table-column prop="phone" label="联系电话" width="130" />
        <el-table-column prop="businessHours" label="营业时间" width="130" />
        <el-table-column prop="activityCount" label="项目数" width="80" align="center" />
        <el-table-column label="评分" width="90" align="center">
          <template #default="{ row }">
            <span class="price">{{ row.rating || '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
              {{ row.status === 1 ? '营业中' : '已下线' }}
            </el-tag>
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
              {{ row.status === 1 ? '下线' : '上线' }}
            </el-button>
            <el-button text type="primary" size="small" @click="$router.push('/merchant/activities')">
              项目
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="dialog" :title="form.id ? '编辑门店' : '新增门店'" width="720px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="门店名称" prop="venueName">
              <el-input v-model="form.venueName" placeholder="例如 迷城探案馆·静安店" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="联系电话" prop="phone">
              <el-input v-model="form.phone" placeholder="门店对外电话" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="详细地址" prop="address">
          <el-input v-model="form.address" placeholder="上海市静安区南京西路 1266 号恒隆广场 5 层" />
        </el-form-item>
        <el-row :gutter="16">
          <el-col :span="8">
            <el-form-item label="城市" prop="city">
              <el-input v-model="form.city" placeholder="上海市" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="区县">
              <el-input v-model="form.district" placeholder="静安区" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="营业时间">
              <el-input v-model="form.businessHours" placeholder="10:00-24:00" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="纬度">
              <el-input v-model="form.latitude" placeholder="31.2304" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="经度">
              <el-input v-model="form.longitude" placeholder="121.4737" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="门店简介">
          <el-input v-model="form.description" type="textarea" :rows="3" placeholder="介绍门店特色、主题数量、停车信息等" />
        </el-form-item>
        <el-form-item label="设施标签">
          <el-input v-model="form.facilities" placeholder="多个用英文逗号分隔，例如 免费停车,WiFi,储物柜" />
        </el-form-item>
        <el-form-item label="封面图">
          <el-input v-model="form.coverImage" placeholder="图片 URL，留空则显示渐变占位" />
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
import { merchantVenueApi } from '@/api'
import { coverUrl } from '@/utils/format'

const loading = ref(false)
const saving = ref(false)
const dialog = ref(false)
const rows = ref([])
const filterStatus = ref(null)
const formRef = ref(null)

const form = reactive({
  id: null,
  venueName: '',
  address: '',
  city: '上海市',
  district: '',
  latitude: '',
  longitude: '',
  phone: '',
  coverImage: '',
  images: '',
  description: '',
  businessHours: '10:00-24:00',
  facilities: '',
  status: 1
})

const rules = {
  venueName: [{ required: true, message: '请输入门店名称', trigger: 'blur' }],
  address: [{ required: true, message: '请输入详细地址', trigger: 'blur' }],
  city: [{ required: true, message: '请输入城市', trigger: 'blur' }]
}

async function load() {
  loading.value = true
  try {
    rows.value = (await merchantVenueApi.list({ status: filterStatus.value })) || []
  } finally {
    loading.value = false
  }
}

function openForm(row) {
  if (row) {
    Object.assign(form, {
      id: row.id,
      venueName: row.venueName,
      address: row.address,
      city: row.city,
      district: row.district,
      latitude: row.latitude,
      longitude: row.longitude,
      phone: row.phone,
      coverImage: row.coverImage,
      description: row.description,
      businessHours: row.businessHours,
      facilities: Array.isArray(row.facilities) ? row.facilities.join(',') : row.facilities,
      status: row.status
    })
  } else {
    Object.assign(form, {
      id: null,
      venueName: '',
      address: '',
      city: '上海市',
      district: '',
      latitude: '',
      longitude: '',
      phone: '',
      coverImage: '',
      images: '',
      description: '',
      businessHours: '10:00-24:00',
      facilities: '',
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
    await merchantVenueApi.save({ ...form })
    ElMessage.success('已保存')
    dialog.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function toggle(row) {
  const next = row.status === 1 ? 0 : 1
  await merchantVenueApi.changeStatus(row.id, next)
  ElMessage.success(next === 1 ? '已上线' : '已下线')
  load()
}

onMounted(load)
</script>
