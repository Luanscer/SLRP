<template>
  <div class="page apply-page">
    <div class="head">
      <h1>商家入驻申请</h1>
      <p class="muted">
        提交资料后由平台审核，审核通过即可使用商家后台创建门店、发布体验项目。
      </p>
    </div>

    <div v-loading="loading" class="card">
      <!-- 状态提示 -->
      <template v-if="record && record.auditStatus === 0">
        <div class="status-box pending">
          <div class="s-icon">⏳</div>
          <div>
            <div class="s-title">申请已提交，等待平台审核</div>
            <div class="s-desc">
              我们会在平台审核后通过站内消息通知你，请留意顶部铃铛。
            </div>
          </div>
        </div>

        <el-descriptions :column="2" border class="info">
          <el-descriptions-item label="商家名称">{{ record.merchantName }}</el-descriptions-item>
          <el-descriptions-item label="联系人">{{ record.contactName }}</el-descriptions-item>
          <el-descriptions-item label="联系电话">{{ record.contactPhone }}</el-descriptions-item>
          <el-descriptions-item label="营业执照号">{{ record.licenseNo || '—' }}</el-descriptions-item>
          <el-descriptions-item label="邮箱">{{ record.email || '—' }}</el-descriptions-item>
          <el-descriptions-item label="提交时间">{{ fmt(record.createTime) }}</el-descriptions-item>
          <el-descriptions-item label="商家简介" :span="2">{{ record.description || '—' }}</el-descriptions-item>
        </el-descriptions>
      </template>

      <template v-else-if="record && record.auditStatus === 1">
        <div class="status-box approved">
          <div class="s-icon">✅</div>
          <div>
            <div class="s-title">入驻审核已通过</div>
            <div class="s-desc">
              你的账号已升级为商家，可前往商家后台管理门店和项目（如未生效请重新登录）。
            </div>
          </div>
        </div>

        <el-descriptions :column="2" border class="info">
          <el-descriptions-item label="商家名称">{{ record.merchantName }}</el-descriptions-item>
          <el-descriptions-item label="联系人">{{ record.contactName }}</el-descriptions-item>
          <el-descriptions-item label="联系电话">{{ record.contactPhone }}</el-descriptions-item>
          <el-descriptions-item label="营业执照号">{{ record.licenseNo || '—' }}</el-descriptions-item>
          <el-descriptions-item label="审核时间">{{ fmt(record.auditTime) }}</el-descriptions-item>
          <el-descriptions-item label="审核意见">{{ record.auditRemark || '—' }}</el-descriptions-item>
        </el-descriptions>

        <div class="actions">
          <el-button type="primary" @click="goAdmin">进入商家后台</el-button>
        </div>
      </template>

      <template v-else>
        <!-- 未提交过 / 已驳回：显示表单 -->
        <el-alert
          v-if="record && record.auditStatus === 2"
          type="error"
          :closable="false"
          show-icon
          class="reject-tip"
          :title="`入驻申请被驳回：${record.auditRemark || '资料不符合要求'}`"
          description="请根据审核意见修改资料后重新提交。"
        />

        <el-form
          ref="formRef"
          :model="form"
          :rules="rules"
          label-width="110px"
          class="apply-form"
        >
          <el-form-item label="商家名称" prop="merchantName">
            <el-input v-model="form.merchantName" maxlength="100" placeholder="如：陶心手作工作室" />
          </el-form-item>
          <el-form-item label="营业执照号" prop="licenseNo">
            <el-input v-model="form.licenseNo" maxlength="50" placeholder="选填，个体户/公司执照编号" />
          </el-form-item>
          <el-form-item label="联系人" prop="contactName">
            <el-input v-model="form.contactName" maxlength="50" placeholder="负责人姓名" />
          </el-form-item>
          <el-form-item label="联系电话" prop="contactPhone">
            <el-input v-model="form.contactPhone" maxlength="20" placeholder="用于平台联系，不会对外展示" />
          </el-form-item>
          <el-form-item label="邮箱" prop="email">
            <el-input v-model="form.email" maxlength="100" placeholder="选填" />
          </el-form-item>
          <el-form-item label="Logo 地址" prop="logo">
            <el-input v-model="form.logo" maxlength="255" placeholder="选填，图片 URL" />
          </el-form-item>
          <el-form-item label="商家简介" prop="description">
            <el-input
              v-model="form.description"
              type="textarea"
              :rows="3"
              maxlength="500"
              show-word-limit
              placeholder="选填，介绍你的门店与特色（500 字以内）"
            />
          </el-form-item>

          <el-form-item>
            <el-button type="primary" :loading="submitting" @click="submit">
              {{ record && record.auditStatus === 2 ? '重新提交申请' : '提交申请' }}
            </el-button>
            <el-button @click="router.push('/mine')">返回个人中心</el-button>
          </el-form-item>
        </el-form>
      </template>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { merchantApplyApi } from '@/api'
import { useUserStore } from '@/stores/user'

const router = useRouter()
const store = useUserStore()

const loading = ref(false)
const submitting = ref(false)
const record = ref(null)
const formRef = ref(null)

const form = reactive({
  merchantName: '',
  licenseNo: '',
  contactName: '',
  contactPhone: '',
  email: '',
  logo: '',
  description: ''
})

const rules = {
  merchantName: [{ required: true, message: '请输入商家名称', trigger: 'blur' }],
  contactName: [{ required: true, message: '请输入联系人', trigger: 'blur' }],
  contactPhone: [
    { required: true, message: '请输入联系电话', trigger: 'blur' },
    { pattern: /^1[3-9]\d{9}$/, message: '请输入正确的 11 位手机号', trigger: 'blur' }
  ]
}

function fmt(t) {
  return t ? String(t).replace('T', ' ').slice(0, 16) : '—'
}

function fillForm(r) {
  form.merchantName = r.merchantName || ''
  form.licenseNo = r.licenseNo || ''
  form.contactName = r.contactName || ''
  form.contactPhone = r.contactPhone || store.user?.phone || ''
  form.email = r.email || ''
  form.logo = r.logo || ''
  form.description = r.description || ''
}

async function load() {
  loading.value = true
  try {
    const r = await merchantApplyApi.mine()
    record.value = r || null
    if (r) fillForm(r)
  } catch {
    // 30010 尚未提交过入驻申请：正常进入空白表单，不弹错误提示
    record.value = null
  } finally {
    loading.value = false
  }
  if (!record.value && store.user?.phone) {
    form.contactPhone = store.user.phone
  }
}

async function submit() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  submitting.value = true
  try {
    await merchantApplyApi.apply({ ...form })
    ElMessage.success('入驻申请已提交，请等待平台审核')
    await load()
  } catch {
    /* 错误提示由拦截器统一给出 */
  } finally {
    submitting.value = false
  }
}

function goAdmin() {
  window.open(`${window.location.protocol}//${window.location.hostname}:5174/login`, '_blank')
}

onMounted(load)
</script>

<style scoped>
.apply-page {
  max-width: 860px;
}

.head {
  margin-bottom: 16px;
}

.head h1 {
  margin: 0 0 8px;
  font-size: 24px;
}

.apply-form {
  max-width: 620px;
  margin-top: 8px;
}

.status-box {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 16px 20px;
  border-radius: 10px;
  margin-bottom: 18px;
}

.status-box.pending {
  background: #fff7e6;
  border: 1px solid #ffd591;
}

.status-box.approved {
  background: #f0fff4;
  border: 1px solid #b7eb8f;
}

.s-icon {
  font-size: 26px;
  line-height: 1;
}

.s-title {
  font-weight: 600;
  font-size: 15px;
  margin-bottom: 4px;
}

.s-desc {
  color: var(--ink-2);
  font-size: 13px;
  line-height: 1.6;
}

.reject-tip {
  margin-bottom: 16px;
}

.actions {
  margin-top: 18px;
}
</style>
