<template>
  <div>
    <div class="panel">
      <div class="toolbar">
        <span class="muted">体验项目</span>
        <el-select v-model="activityId" placeholder="选择项目" style="width: 240px" @change="onActivityChange">
          <el-option v-for="a in activities" :key="a.id" :label="a.title" :value="a.id" />
        </el-select>
        <el-date-picker
          v-model="fromDate"
          type="date"
          placeholder="起始日期"
          value-format="YYYY-MM-DD"
          style="width: 160px"
          @change="loadSessions"
        />
        <el-select v-model="days" style="width: 120px" @change="loadSessions">
          <el-option label="未来 7 天" :value="7" />
          <el-option label="未来 14 天" :value="14" />
          <el-option label="未来 30 天" :value="30" />
        </el-select>
        <span class="spacer" />
        <el-button @click="openTemplateDialog">周模板</el-button>
        <el-button type="primary" @click="openSessionForm()">新增场次</el-button>
      </div>

      <el-alert
        v-if="!activityId"
        type="info"
        :closable="false"
        show-icon
        title="请先选择一个体验项目，场次挂在项目下。"
      />

      <template v-else>
        <div class="muted" style="font-size: 13px; margin-bottom: 12px">
          共 {{ sessions.length }} 个场次，其中可约
          <b style="color: #e8590c">{{ bookableCount }}</b> 个。剩余名额为 0 的场次会自动标记为已满。
        </div>

        <div v-loading="loading">
          <div v-for="group in groupedSessions" :key="group.date" style="margin-bottom: 18px">
            <div style="font-weight: 600; margin-bottom: 8px">
              {{ group.date }}
              <span class="muted" style="font-weight: 400; font-size: 12px; margin-left: 8px">
                {{ group.items.length }} 场
              </span>
            </div>
            <div class="slot-grid">
              <div
                v-for="s in group.items"
                :key="s.id"
                class="slot"
                :class="{ full: s.remainingSeats === 0 && s.status !== 3, closed: s.status === 3 }"
              >
                <div class="time">{{ hm(s.startTime) }} - {{ hm(s.endTime) }}</div>
                <div class="meta">
                  ¥{{ money(s.price) }} · 剩 {{ s.remainingSeats }}/{{ s.totalSeats }}
                </div>
                <div class="meta">
                  <el-tag :type="sessionTagType(s)" size="small">{{ s.statusText }}</el-tag>
                </div>
                <div style="margin-top: 8px; display: flex; gap: 6px">
                  <el-button text type="primary" size="small" @click="openSessionForm(s)">编辑</el-button>
                  <el-button
                    text
                    type="warning"
                    size="small"
                    :disabled="s.status === 3"
                    @click="closeSession(s)"
                  >
                    关闭
                  </el-button>
                </div>
              </div>
            </div>
          </div>
          <el-empty v-if="!sessions.length" description="该时段还没有排期" />
        </div>
      </template>
    </div>

    <!-- 场次表单 -->
    <el-dialog v-model="sessionDialog" :title="sessionForm.id ? '编辑场次' : '新增场次'" width="560px" destroy-on-close>
      <el-form ref="sessionFormRef" :model="sessionForm" :rules="sessionRules" label-width="90px">
        <el-form-item label="日期" prop="sessionDate">
          <el-date-picker
            v-model="sessionForm.sessionDate"
            type="date"
            value-format="YYYY-MM-DD"
            placeholder="选择日期"
            style="width: 100%"
          />
        </el-form-item>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="开始时间" prop="startTime">
              <el-time-picker
                v-model="sessionForm.startTime"
                value-format="HH:mm:ss"
                format="HH:mm"
                placeholder="开始"
                style="width: 100%"
                @change="autoEnd"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="结束时间" prop="endTime">
              <el-time-picker
                v-model="sessionForm.endTime"
                value-format="HH:mm:ss"
                format="HH:mm"
                placeholder="结束"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="总名额" prop="totalSeats">
              <el-input-number v-model="sessionForm.totalSeats" :min="1" :max="500" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="单价">
              <el-input v-model="sessionForm.price" placeholder="留空则用项目价格" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="备注">
          <el-input v-model="sessionForm.remark" placeholder="例如 加开场 / DM 请假调整" />
        </el-form-item>
        <div class="form-tip">
          提示：修改总名额时，系统按「已售 = 原总数 - 原剩余」同步剩余名额，不会把已售出的名额吃掉。
        </div>
      </el-form>
      <template #footer>
        <el-button @click="sessionDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitSession">保存</el-button>
      </template>
    </el-dialog>

    <!-- 周模板 -->
    <el-dialog v-model="templateDialog" title="周模板与批量生成" width="820px" destroy-on-close>
      <el-alert
        type="info"
        :closable="false"
        show-icon
        title="周模板用于批量排期：例如「每周六 10:00 一场」，选好日期区间点生成，系统会跳过已存在的同日期同开始时间场次。"
        style="margin-bottom: 14px"
      />
      <div class="toolbar">
        <el-button type="primary" size="small" @click="openTemplateForm()">新增模板</el-button>
        <span class="spacer" />
        <el-date-picker
          v-model="genFrom"
          type="date"
          placeholder="生成起始日期"
          value-format="YYYY-MM-DD"
          style="width: 160px"
        />
        <el-select v-model="genDays" style="width: 130px">
          <el-option label="未来 7 天" :value="7" />
          <el-option label="未来 14 天" :value="14" />
          <el-option label="未来 30 天" :value="30" />
        </el-select>
        <el-button type="success" size="small" :loading="generating" @click="generate">批量生成</el-button>
      </div>

      <el-table :data="templates" size="small" empty-text="还没有周模板">
        <el-table-column label="星期" width="90">
          <template #default="{ row }">{{ weekText(row.dayOfWeek) }}</template>
        </el-table-column>
        <el-table-column label="时间" width="140">
          <template #default="{ row }">{{ hm(row.startTime) }} - {{ hm(row.endTime) }}</template>
        </el-table-column>
        <el-table-column prop="totalSeats" label="名额" width="80" align="center" />
        <el-table-column label="价格" width="100" align="right">
          <template #default="{ row }">¥{{ money(row.price) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="130">
          <template #default="{ row }">
            <el-button text type="primary" size="small" @click="openTemplateForm(row)">编辑</el-button>
            <el-button text type="danger" size="small" @click="removeTemplate(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-dialog>

    <!-- 模板表单 -->
    <el-dialog v-model="templateFormDialog" :title="templateForm.id ? '编辑模板' : '新增模板'" width="480px" append-to-body destroy-on-close>
      <el-form :model="templateForm" label-width="90px">
        <el-form-item label="星期">
          <el-select v-model="templateForm.dayOfWeek" style="width: 100%">
            <el-option v-for="(w, i) in WEEK" :key="i" :label="w" :value="i + 1" />
          </el-select>
        </el-form-item>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="开始">
              <el-time-picker v-model="templateForm.startTime" value-format="HH:mm:ss" format="HH:mm" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="结束">
              <el-time-picker v-model="templateForm.endTime" value-format="HH:mm:ss" format="HH:mm" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="名额">
          <el-input-number v-model="templateForm.totalSeats" :min="1" :max="500" style="width: 100%" />
        </el-form-item>
        <el-form-item label="价格">
          <el-input v-model="templateForm.price" placeholder="留空则用项目价格" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="templateFormDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitTemplate">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { merchantActivityApi, merchantSessionApi } from '@/api'
import { money } from '@/utils/format'

const WEEK = ['周一', '周二', '周三', '周四', '周五', '周六', '周日']
const route = useRoute()

const loading = ref(false)
const saving = ref(false)
const generating = ref(false)
const activities = ref([])
const activityId = ref(null)
const fromDate = ref(null)
const days = ref(14)
const sessions = ref([])

const sessionDialog = ref(false)
const sessionFormRef = ref(null)
const sessionForm = reactive({
  id: null,
  activityId: null,
  sessionDate: '',
  startTime: '10:00:00',
  endTime: '12:00:00',
  totalSeats: 8,
  price: '',
  minGroupSize: 0,
  remark: '',
  status: 1
})

const sessionRules = {
  sessionDate: [{ required: true, message: '请选择日期', trigger: 'change' }],
  startTime: [{ required: true, message: '请选择开始时间', trigger: 'change' }],
  endTime: [{ required: true, message: '请选择结束时间', trigger: 'change' }],
  totalSeats: [{ required: true, message: '请输入名额', trigger: 'blur' }]
}

const templateDialog = ref(false)
const templates = ref([])
const genFrom = ref(null)
const genDays = ref(14)
const templateFormDialog = ref(false)
const templateForm = reactive({
  id: null,
  activityId: null,
  dayOfWeek: 6,
  startTime: '10:00:00',
  endTime: '12:00:00',
  totalSeats: 8,
  price: '',
  minGroupSize: 0,
  status: 1
})

function hm(t) {
  return t ? String(t).slice(0, 5) : ''
}

function weekText(d) {
  return WEEK[(d || 1) - 1] || '-'
}

function sessionTagType(s) {
  if (s.status === 3) return 'info'
  if (s.status === 2) return 'warning'
  if (s.status === 4) return 'info'
  return 'success'
}

const bookableCount = computed(() => sessions.value.filter((s) => s.bookable).length)

/** 按日期分组，便于运营按天核对排期 */
const groupedSessions = computed(() => {
  const map = new Map()
  for (const s of sessions.value) {
    const d = String(s.sessionDate).slice(0, 10)
    if (!map.has(d)) map.set(d, [])
    map.get(d).push(s)
  }
  return Array.from(map.entries())
    .sort((a, b) => (a[0] < b[0] ? -1 : 1))
    .map(([date, items]) => ({ date, items }))
})

async function loadActivities() {
  try {
    const list = (await merchantActivityApi.list({})) || []
    activities.value = list
    // 支持从项目页带 activityId 跳过来，省一次选择
    const fromQuery = route.query.activityId ? Number(route.query.activityId) : null
    if (fromQuery && list.some((a) => a.id === fromQuery)) {
      activityId.value = fromQuery
    } else if (list.length) {
      activityId.value = list[0].id
    }
    if (activityId.value) loadSessions()
  } catch (e) {
    activities.value = []
  }
}

async function loadSessions() {
  if (!activityId.value) return
  loading.value = true
  try {
    sessions.value =
      (await merchantSessionApi.list({
        activityId: activityId.value,
        from: fromDate.value || undefined,
        days: days.value
      })) || []
  } finally {
    loading.value = false
  }
}

function onActivityChange() {
  loadSessions()
}

function openSessionForm(row) {
  if (!activityId.value) {
    ElMessage.warning('请先选择项目')
    return
  }
  if (row) {
    Object.assign(sessionForm, {
      id: row.id,
      activityId: activityId.value,
      sessionDate: String(row.sessionDate).slice(0, 10),
      startTime: row.startTime,
      endTime: row.endTime,
      totalSeats: row.totalSeats,
      price: row.price,
      minGroupSize: row.minGroupSize || 0,
      remark: '',
      status: row.status
    })
  } else {
    Object.assign(sessionForm, {
      id: null,
      activityId: activityId.value,
      sessionDate: fromDate.value || new Date().toISOString().slice(0, 10),
      startTime: '10:00:00',
      endTime: '12:00:00',
      totalSeats: 8,
      price: '',
      minGroupSize: 0,
      remark: '',
      status: 1
    })
  }
  sessionDialog.value = true
}

/** 选完开始时间按项目时长自动补结束时间，减少手填错误 */
function autoEnd(val) {
  if (!val) return
  const act = activities.value.find((a) => a.id === activityId.value)
  const dur = act && act.durationMinutes ? act.durationMinutes : 120
  const [h, m] = String(val).split(':').map(Number)
  const total = h * 60 + m + dur
  const eh = Math.floor(total / 60) % 24
  const em = total % 60
  sessionForm.endTime = `${String(eh).padStart(2, '0')}:${String(em).padStart(2, '0')}:00`
}

async function submitSession() {
  if (!sessionFormRef.value) return
  try {
    await sessionFormRef.value.validate()
  } catch (e) {
    return
  }
  saving.value = true
  try {
    await merchantSessionApi.save({ ...sessionForm })
    ElMessage.success('已保存')
    sessionDialog.value = false
    loadSessions()
  } finally {
    saving.value = false
  }
}

async function closeSession(row) {
  try {
    await ElMessageBox.confirm(
      `确定关闭 ${String(row.sessionDate).slice(0, 10)} ${hm(row.startTime)} 的场次吗？已售出的场次不允许直接关闭。`,
      '关闭场次',
      { type: 'warning' }
    )
  } catch (e) {
    return
  }
  await merchantSessionApi.close(row.id)
  ElMessage.success('场次已关闭')
  loadSessions()
}

async function openTemplateDialog() {
  if (!activityId.value) {
    ElMessage.warning('请先选择项目')
    return
  }
  templateDialog.value = true
  loadTemplates()
}

async function loadTemplates() {
  try {
    templates.value = (await merchantSessionApi.templateList(activityId.value)) || []
  } catch (e) {
    templates.value = []
  }
}

function openTemplateForm(row) {
  if (row) {
    Object.assign(templateForm, {
      id: row.id,
      activityId: activityId.value,
      dayOfWeek: row.dayOfWeek,
      startTime: row.startTime,
      endTime: row.endTime,
      totalSeats: row.totalSeats,
      price: row.price,
      minGroupSize: row.minGroupSize || 0,
      status: row.status
    })
  } else {
    Object.assign(templateForm, {
      id: null,
      activityId: activityId.value,
      dayOfWeek: 6,
      startTime: '10:00:00',
      endTime: '12:00:00',
      totalSeats: 8,
      price: '',
      minGroupSize: 0,
      status: 1
    })
  }
  templateFormDialog.value = true
}

async function submitTemplate() {
  saving.value = true
  try {
    await merchantSessionApi.saveTemplate({ ...templateForm })
    ElMessage.success('模板已保存')
    templateFormDialog.value = false
    loadTemplates()
  } finally {
    saving.value = false
  }
}

async function removeTemplate(row) {
  try {
    await ElMessageBox.confirm(`确定删除「${weekText(row.dayOfWeek)} ${hm(row.startTime)}」模板吗？`, '删除模板', {
      type: 'warning'
    })
  } catch (e) {
    return
  }
  await merchantSessionApi.deleteTemplate(row.id)
  ElMessage.success('已删除')
  loadTemplates()
}

async function generate() {
  generating.value = true
  try {
    const n = await merchantSessionApi.generate({
      activityId: activityId.value,
      fromDate: genFrom.value || undefined,
      days: genDays.value
    })
    ElMessage.success(`已生成 ${n} 个场次${n === 0 ? '（模板对应日期都已存在）' : ''}`)
    loadSessions()
  } finally {
    generating.value = false
  }
}

onMounted(loadActivities)
</script>
