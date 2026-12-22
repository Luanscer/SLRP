<template>
  <div>
    <div class="panel">
      <div class="toolbar">
        <el-input
          v-model="query.keyword"
          placeholder="券名称"
          clearable
          style="width: 180px"
          @keyup.enter="reload"
          @clear="reload"
        />
        <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 130px" @change="reload">
          <el-option label="启用" :value="1" />
          <el-option label="停用" :value="0" />
        </el-select>
        <el-button type="primary" @click="reload">查询</el-button>
        <span class="spacer" />
        <el-button type="primary" @click="openForm()">新建优惠券</el-button>
      </div>

      <el-alert
        type="info"
        :closable="false"
        show-icon
        title="发行总量 0 表示不限量；已有用户领取的券不能删除，也不能修改券类型、门槛、面额（折扣）和限定门店，可停用或新建一张。"
        style="margin-bottom: 14px"
      />

      <el-table v-loading="loading" :data="rows" empty-text="还没有优惠券">
        <el-table-column prop="title" label="券名称" min-width="170" show-overflow-tooltip />
        <el-table-column label="类型 / 规则" width="160">
          <template #default="{ row }">
            <el-tag :type="row.type === 1 ? 'warning' : 'success'" size="small">
              {{ row.type === 1 ? '满减' : '折扣' }}
            </el-tag>
            <span class="rule-text">{{ ruleText(row) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="发行 / 剩余" width="110" align="center">
          <template #default="{ row }">
            {{ row.totalCount > 0 ? row.totalCount : '不限' }} / {{ row.totalCount > 0 ? row.remainCount : '不限' }}
          </template>
        </el-table-column>
        <el-table-column label="已领 / 已用" width="110" align="center">
          <template #default="{ row }">{{ row.receivedCount || 0 }} / {{ row.usedCount || 0 }}</template>
        </el-table-column>
        <el-table-column label="每人限领" width="90" align="center">
          <template #default="{ row }">{{ row.limitPerUser }} 张</template>
        </el-table-column>
        <el-table-column label="适用范围" width="150" show-overflow-tooltip>
          <template #default="{ row }">
            {{ row.limitVenueId ? '门店 #' + row.limitVenueId + (row.limitVenueName ? ' ' + row.limitVenueName : '') : '全平台' }}
          </template>
        </el-table-column>
        <el-table-column label="有效期" width="190">
          <template #default="{ row }">
            <div class="muted">{{ dt(row.startTime) }}</div>
            <div class="muted">{{ dt(row.endTime) }}</div>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="80" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
              {{ row.status === 1 ? '启用' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <el-button text type="primary" size="small" @click="openForm(row)">编辑</el-button>
            <el-button text size="small" @click="toggle(row)">{{ row.status === 1 ? '停用' : '启用' }}</el-button>
            <el-button text type="danger" size="small" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="table-pager">
        <el-pagination
          v-model:current-page="pageNum"
          v-model:page-size="pageSize"
          :total="total"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next"
          @current-change="load"
          @size-change="reload"
        />
      </div>
    </div>

    <el-dialog v-model="dialog" :title="form.id ? '编辑优惠券' : '新建优惠券'" width="640px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="110px">
        <el-form-item label="券名称" prop="title">
          <el-input v-model="form.title" maxlength="100" placeholder="例如 新客满 100 减 20" />
        </el-form-item>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="券类型" prop="type">
              <el-radio-group v-model="form.type" :disabled="isEditing && form.receivedCount > 0">
                <el-radio :value="1">满减</el-radio>
                <el-radio :value="2">折扣</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="使用门槛" prop="threshold">
              <el-input-number
                v-model="form.threshold"
                :min="0"
                :precision="2"
                :step="10"
                :disabled="isEditing && form.receivedCount > 0"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item :label="form.type === 1 ? '满减面额' : '折扣率'" prop="value">
          <el-input-number
            v-model="form.value"
            :min="0.01"
            :max="form.type === 2 ? 0.99 : 99999"
            :precision="2"
            :step="form.type === 2 ? 0.05 : 5"
            :disabled="isEditing && form.receivedCount > 0"
            style="width: 200px"
          />
          <span class="form-tip" style="margin-left: 10px">
            {{ form.type === 1 ? '满足门槛直接减掉的金额' : '0.85 表示 8.5 折，需小于 1' }}
          </span>
        </el-form-item>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="发行总量" prop="totalCount">
              <el-input-number v-model="form.totalCount" :min="0" :step="10" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="每人限领" prop="limitPerUser">
              <el-input-number v-model="form.limitPerUser" :min="1" :max="99" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <div class="form-tip" style="margin: -6px 0 14px 110px">发行总量填 0 表示不限量；修改时剩余量按「总量 - 已领取」重算。</div>
        <el-form-item label="限定门店">
          <el-select
            v-model="form.limitVenueId"
            clearable
            filterable
            placeholder="留空表示全平台通用"
            :disabled="isEditing && form.receivedCount > 0"
            style="width: 100%"
          >
            <el-option v-for="v in venues" :key="v.id" :label="`#${v.id} ${v.venueName}`" :value="v.id" />
          </el-select>
        </el-form-item>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="生效时间" prop="startTime">
              <el-date-picker
                v-model="form.startTime"
                type="datetime"
                value-format="YYYY-MM-DDTHH:mm:ss"
                format="YYYY-MM-DD HH:mm"
                placeholder="选择开始时间"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="失效时间" prop="endTime">
              <el-date-picker
                v-model="form.endTime"
                type="datetime"
                value-format="YYYY-MM-DDTHH:mm:ss"
                format="YYYY-MM-DD HH:mm"
                placeholder="选择结束时间"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio :value="1">启用</el-radio>
            <el-radio :value="0">停用</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" placeholder="可选" />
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
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { adminCouponApi, adminVenueApi } from '@/api'
import { dt } from '@/utils/format'

const loading = ref(false)
const saving = ref(false)
const dialog = ref(false)
const rows = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const formRef = ref(null)
const venues = ref([])

const query = reactive({ keyword: '', status: null })

const form = reactive({
  id: null,
  title: '',
  type: 1,
  threshold: 0,
  value: 0,
  totalCount: 0,
  limitPerUser: 1,
  limitVenueId: null,
  startTime: '',
  endTime: '',
  status: 1,
  remark: '',
  receivedCount: 0
})

const isEditing = computed(() => !!form.id)

const rules = {
  title: [{ required: true, message: '请输入券名称', trigger: 'blur' }],
  value: [{ required: true, message: '请输入面额 / 折扣', trigger: 'blur' }],
  startTime: [{ required: true, message: '请选择生效时间', trigger: 'change' }],
  endTime: [{ required: true, message: '请选择失效时间', trigger: 'change' }]
}

function ruleText(row) {
  if (row.type === 1) {
    const t = Number(row.threshold || 0)
    return t > 0 ? `满 ${t} 减 ${Number(row.value)}` : `无门槛减 ${Number(row.value)}`
  }
  return `${(Number(row.value) * 10).toFixed(1)} 折`
}

async function load() {
  loading.value = true
  try {
    const page = await adminCouponApi.page({
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      keyword: query.keyword || undefined,
      status: query.status === null || query.status === '' ? undefined : query.status
    })
    rows.value = (page && page.records) || []
    total.value = (page && page.total) || 0
  } finally {
    loading.value = false
  }
}

function reload() {
  pageNum.value = 1
  load()
}

async function loadVenues() {
  try {
    const page = await adminVenueApi.venuePage({ pageNum: 1, pageSize: 200 })
    venues.value = (page && page.records) || []
  } catch (e) {
    venues.value = []
  }
}

function openForm(row) {
  if (row) {
    Object.assign(form, {
      id: row.id,
      title: row.title,
      type: row.type,
      threshold: Number(row.threshold || 0),
      value: Number(row.value),
      totalCount: row.totalCount || 0,
      limitPerUser: row.limitPerUser || 1,
      limitVenueId: row.limitVenueId || null,
      startTime: row.startTime || '',
      endTime: row.endTime || '',
      status: row.status,
      remark: row.remark || '',
      receivedCount: row.receivedCount || 0
    })
  } else {
    Object.assign(form, {
      id: null,
      title: '',
      type: 1,
      threshold: 0,
      value: 0,
      totalCount: 0,
      limitPerUser: 1,
      limitVenueId: null,
      startTime: '',
      endTime: '',
      status: 1,
      remark: '',
      receivedCount: 0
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
    const payload = {
      id: form.id || undefined,
      title: form.title,
      type: form.type,
      threshold: Number(form.threshold) || 0,
      value: Number(form.value),
      totalCount: Number(form.totalCount) || 0,
      limitPerUser: Number(form.limitPerUser) || 1,
      limitVenueId: form.limitVenueId || null,
      startTime: form.startTime,
      endTime: form.endTime,
      status: form.status,
      remark: form.remark
    }
    await adminCouponApi.save(payload)
    ElMessage.success('已保存')
    dialog.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function toggle(row) {
  const next = row.status === 1 ? 0 : 1
  try {
    await ElMessageBox.confirm(
      next === 0
        ? `确定停用「${row.title}」吗？停用后用户端领券列表不再展示，已领取的券仍可使用。`
        : `确定重新启用「${row.title}」吗？`,
      next === 0 ? '停用优惠券' : '启用优惠券',
      { type: 'warning' }
    )
  } catch (e) {
    return
  }
  await adminCouponApi.changeStatus(row.id, next)
  ElMessage.success(next === 0 ? '已停用' : '已启用')
  load()
}

async function remove(row) {
  try {
    await ElMessageBox.confirm(
      `确定删除「${row.title}」吗？已有用户领取的券不能删除，只能停用。`,
      '删除优惠券',
      { type: 'warning' }
    )
  } catch (e) {
    return
  }
  await adminCouponApi.remove(row.id)
  ElMessage.success('已删除')
  load()
}

onMounted(() => {
  load()
  loadVenues()
})
</script>

<style scoped>
.rule-text {
  margin-left: 6px;
  font-weight: 600;
}
</style>
