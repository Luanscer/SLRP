<template>
  <div>
    <div class="panel">
      <div class="toolbar">
        <el-button type="primary" @click="openForm()">新增品类</el-button>
        <span class="spacer" />
        <span class="muted form-tip">品类用于首页金刚区与项目筛选，删除为逻辑删除，不影响已有项目</span>
      </div>

      <el-table v-loading="loading" :data="rows" empty-text="还没有品类">
        <el-table-column label="图标" width="80" align="center">
          <template #default="{ row }">
            <span style="font-size: 20px">{{ row.icon || '🏷' }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="name" label="品类名称" min-width="160" />
        <el-table-column label="上级品类" width="140">
          <template #default="{ row }">
            {{ row.parentId === 0 ? '顶级品类' : '#' + row.parentId }}
          </template>
        </el-table-column>
        <el-table-column prop="sort" label="排序" width="90" align="center" />
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
              {{ row.status === 1 ? '启用' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button text type="primary" size="small" @click="openForm(row)">编辑</el-button>
            <el-button text type="danger" size="small" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="dialog" :title="form.id ? '编辑品类' : '新增品类'" width="500px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="品类名称" prop="name">
          <el-input v-model="form.name" placeholder="例如 剧本杀" />
        </el-form-item>
        <el-form-item label="图标">
          <el-input v-model="form.icon" placeholder="可用 emoji，例如 🎭" />
        </el-form-item>
        <el-form-item label="上级品类">
          <el-input v-model="form.parentId" placeholder="0 表示顶级品类" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.sort" :min="0" :max="999" style="width: 100%" />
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
import { ElMessage, ElMessageBox } from 'element-plus'
import { categoryApi } from '@/api'

const loading = ref(false)
const saving = ref(false)
const dialog = ref(false)
const rows = ref([])
const formRef = ref(null)

const form = reactive({
  id: null,
  name: '',
  icon: '',
  parentId: 0,
  sort: 0,
  status: 1
})

const rules = {
  name: [{ required: true, message: '请输入品类名称', trigger: 'blur' }]
}

async function load() {
  loading.value = true
  try {
    // 用 all 拿全量（含停用），便于管理员维护
    rows.value = (await categoryApi.all()) || []
  } finally {
    loading.value = false
  }
}

function openForm(row) {
  if (row) {
    Object.assign(form, {
      id: row.id,
      name: row.name,
      icon: row.icon,
      parentId: row.parentId,
      sort: row.sort,
      status: row.status
    })
  } else {
    Object.assign(form, { id: null, name: '', icon: '', parentId: 0, sort: 0, status: 1 })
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
    await categoryApi.save({ ...form, parentId: Number(form.parentId) || 0 })
    ElMessage.success('已保存')
    dialog.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function remove(row) {
  try {
    await ElMessageBox.confirm(
      `确定删除品类「${row.name}」吗？该操作不会影响已归属此品类的项目。`,
      '删除品类',
      { type: 'warning' }
    )
  } catch (e) {
    return
  }
  await categoryApi.remove(row.id)
  ElMessage.success('已删除')
  load()
}

onMounted(load)
</script>
