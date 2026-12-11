<template>
  <div>
    <div class="panel">
      <div class="toolbar">
        <el-input
          v-model="queryActivityId"
          placeholder="按项目 ID 查规则"
          clearable
          style="width: 180px"
          @keyup.enter="load"
          @clear="load"
        />
        <el-input
          v-model="queryVenueId"
          placeholder="按门店 ID 查规则"
          clearable
          style="width: 180px"
          @keyup.enter="load"
          @clear="load"
        />
        <el-button type="primary" @click="load">查询</el-button>
        <el-button @click="reset">查平台默认</el-button>
        <span class="spacer" />
        <el-button type="primary" @click="openForm()">新增规则</el-button>
      </div>

      <el-alert
        type="info"
        :closable="false"
        show-icon
        title="规则按「提前小时数区间」配置手续费率，优先级：项目级 > 门店级 > 平台默认。区间为 [minHoursBefore, maxHoursBefore)，费率 1.00 表示不可退。"
        style="margin-bottom: 14px"
      />

      <el-table v-loading="loading" :data="rows" empty-text="没有匹配的退改规则">
        <el-table-column prop="ruleName" label="规则名称" min-width="180" />
        <el-table-column label="作用范围" width="170">
          <template #default="{ row }">
            <el-tag v-if="row.activityId" type="warning" size="small">项目级 #{{ row.activityId }}</el-tag>
            <el-tag v-else-if="row.venueId" type="primary" size="small">门店级 #{{ row.venueId }}</el-tag>
            <el-tag v-else type="info" size="small">平台默认</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="提前小时区间" width="180" align="center">
          <template #default="{ row }">
            {{ row.minHoursBefore }} ~ {{ row.maxHoursBefore }} 小时
          </template>
        </el-table-column>
        <el-table-column label="手续费率" width="130" align="center">
          <template #default="{ row }">
            <span :style="Number(row.feeRate) >= 1 ? 'color:#f5222d;font-weight:600' : 'font-weight:600'">
              {{ feeText(row.feeRate) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="用户实退" width="140" align="center">
          <template #default="{ row }">
            <span class="muted">{{ refundText(row.feeRate) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
              {{ row.status === 1 ? '启用' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="90" fixed="right">
          <template #default="{ row }">
            <el-button text type="primary" size="small" @click="openForm(row)">编辑</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="dialog" :title="form.id ? '编辑退改规则' : '新增退改规则'" width="600px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="110px">
        <el-form-item label="规则名称" prop="ruleName">
          <el-input v-model="form.ruleName" placeholder="例如 平台默认-24小时以上免费" />
        </el-form-item>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="项目 ID">
              <el-input v-model="form.activityId" placeholder="留空表示不限项目" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="门店 ID">
              <el-input v-model="form.venueId" placeholder="留空表示不限门店" />
            </el-form-item>
          </el-col>
        </el-row>
        <div class="form-tip" style="margin: -6px 0 14px 110px">
          两项都留空即平台默认规则；只填门店则作用于该门店全部项目；填项目则只作用于该项目。
        </div>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="区间下界(h)" prop="minHoursBefore">
              <el-input v-model="form.minHoursBefore" placeholder="例如 24" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="区间上界(h)" prop="maxHoursBefore">
              <el-input v-model="form.maxHoursBefore" placeholder="例如 720" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="手续费率" prop="feeRate">
          <el-input v-model="form.feeRate" placeholder="0.3 表示扣 30%，1.0 表示不可退" />
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio :value="1">启用</el-radio>
            <el-radio :value="0">停用</el-radio>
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
import { adminVenueApi } from '@/api'

const loading = ref(false)
const saving = ref(false)
const dialog = ref(false)
const rows = ref([])
const queryActivityId = ref('')
const queryVenueId = ref('')
const formRef = ref(null)

const form = reactive({
  id: null,
  ruleName: '',
  venueId: '',
  activityId: '',
  minHoursBefore: '',
  maxHoursBefore: '',
  feeRate: '',
  status: 1
})

const rules = {
  ruleName: [{ required: true, message: '请输入规则名称', trigger: 'blur' }],
  minHoursBefore: [{ required: true, message: '请输入区间下界', trigger: 'blur' }],
  maxHoursBefore: [{ required: true, message: '请输入区间上界', trigger: 'blur' }],
  feeRate: [{ required: true, message: '请输入手续费率', trigger: 'blur' }]
}

function feeText(rate) {
  const r = Number(rate)
  if (r >= 1) return '不可退'
  if (r === 0) return '免费退'
  return `扣 ${(r * 100).toFixed(0)}%`
}

function refundText(rate) {
  const r = Number(rate)
  if (r >= 1) return '不退款'
  return `退 ${((1 - r) * 100).toFixed(0)}%`
}

async function load() {
  loading.value = true
  try {
    rows.value =
      (await adminVenueApi.refundRuleList({
        activityId: queryActivityId.value || undefined,
        venueId: queryVenueId.value || undefined
      })) || []
  } finally {
    loading.value = false
  }
}

function reset() {
  queryActivityId.value = ''
  queryVenueId.value = ''
  load()
}

function openForm(row) {
  if (row) {
    Object.assign(form, {
      id: row.id,
      ruleName: row.ruleName,
      venueId: row.venueId || '',
      activityId: row.activityId || '',
      minHoursBefore: row.minHoursBefore,
      maxHoursBefore: row.maxHoursBefore,
      feeRate: row.feeRate,
      status: row.status
    })
  } else {
    Object.assign(form, {
      id: null,
      ruleName: '',
      venueId: '',
      activityId: '',
      minHoursBefore: '',
      maxHoursBefore: '',
      feeRate: '',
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
    await adminVenueApi.saveRefundRule({
      ...form,
      venueId: form.venueId || null,
      activityId: form.activityId || null
    })
    ElMessage.success('已保存')
    dialog.value = false
    load()
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>
