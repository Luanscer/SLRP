<template>
  <div>
    <div class="panel">
      <div class="toolbar">
        <el-input
          v-model="keyword"
          placeholder="搜索手机号 / 昵称"
          clearable
          style="width: 220px"
          @keyup.enter="reload"
          @clear="reload"
        />
        <el-button type="primary" @click="reload">查询</el-button>
        <span class="spacer" />
        <span class="muted form-tip">停用后用户无法登录，已产生的订单不受影响</span>
      </div>

      <el-table v-loading="loading" :data="filtered" empty-text="没有匹配的用户">
        <el-table-column label="用户" width="200">
          <template #default="{ row }">
            <div style="display: flex; align-items: center; gap: 8px">
              <el-avatar :size="30" :src="row.avatar || ''">
                {{ (row.username || row.phone || 'U').slice(0, 1) }}
              </el-avatar>
              <div style="min-width: 0">
                <div class="ellipsis">{{ row.username || '未设置昵称' }}</div>
                <div class="muted" style="font-size: 12px">{{ row.phone }}</div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="realName" label="真实姓名" width="110">
          <template #default="{ row }">{{ row.realName || '—' }}</template>
        </el-table-column>
        <el-table-column label="性别" width="70" align="center">
          <template #default="{ row }">
            {{ row.gender === 1 ? '男' : row.gender === 2 ? '女' : '—' }}
          </template>
        </el-table-column>
        <el-table-column label="角色" width="110" align="center">
          <template #default="{ row }">
            <el-tag :type="row.role === 'ADMIN' ? 'danger' : row.role === 'MERCHANT' ? 'warning' : 'info'" size="small">
              {{ ROLE_TEXT[row.role] || row.role }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
              {{ row.status === 1 ? '正常' : '已停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="最近登录" width="160">
          <template #default="{ row }">{{ dt(row.lastLogin) }}</template>
        </el-table-column>
        <el-table-column label="注册时间" width="160">
          <template #default="{ row }">{{ dt(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="110" fixed="right">
          <template #default="{ row }">
            <el-button
              text
              :type="row.status === 1 ? 'danger' : 'success'"
              size="small"
              :disabled="row.role === 'ADMIN'"
              @click="toggle(row)"
            >
              {{ row.status === 1 ? '停用' : '启用' }}
            </el-button>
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
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { adminUserApi } from '@/api'
import { dt, ROLE_TEXT } from '@/utils/format'

const loading = ref(false)
const rows = ref([])
const total = ref(0)
const keyword = ref('')
const pageNum = ref(1)
const pageSize = ref(10)

/**
 * 后端 /admin/user/page 只接受分页参数，没有关键词检索。
 * 为保证「搜索框不是摆设」，这里对当前页做前端过滤；跨页检索需要有检索接口后替换。
 */
const filtered = computed(() => {
  const kw = (keyword.value || '').trim()
  if (!kw) return rows.value
  return rows.value.filter(
    (u) =>
      String(u.phone || '').includes(kw) ||
      String(u.username || '').toLowerCase().includes(kw.toLowerCase())
  )
})

async function load() {
  loading.value = true
  try {
    const page = await adminUserApi.page({ pageNum: pageNum.value, pageSize: pageSize.value })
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

async function toggle(row) {
  const next = row.status === 1 ? 0 : 1
  try {
    await ElMessageBox.confirm(
      next === 0
        ? `确定停用「${row.username || row.phone}」吗？停用后该账号无法登录。`
        : `确定恢复「${row.username || row.phone}」的账号吗？`,
      next === 0 ? '停用用户' : '启用用户',
      { type: 'warning' }
    )
  } catch (e) {
    return
  }
  await adminUserApi.changeStatus(row.id, next)
  ElMessage.success(next === 1 ? '已启用' : '已停用')
  load()
}

onMounted(load)
</script>
