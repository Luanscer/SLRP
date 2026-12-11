<template>
  <div class="login-wrap">
    <div class="login-card">
      <div class="brand">
        <div class="mark">闲</div>
        <h1>闲时预约 · 后台</h1>
        <p>线下休闲体验预约平台<br />商家经营 / 平台运营工作台</p>
        <ul>
          <li>场次级库存，实时余量</li>
          <li>到店核销，一码通行</li>
          <li>阶梯退改，规则可配</li>
        </ul>
      </div>
      <div class="form-side">
        <h2>账号登录</h2>
        <p class="muted tip">仅商家与平台管理员可登录</p>
        <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent>
          <el-form-item label="手机号" prop="phone">
            <el-input v-model="form.phone" placeholder="请输入手机号" size="large" clearable />
          </el-form-item>
          <el-form-item label="密码" prop="password">
            <el-input
              v-model="form.password"
              type="password"
              placeholder="请输入密码"
              size="large"
              show-password
              @keyup.enter="submit"
            />
          </el-form-item>
          <el-button type="primary" size="large" style="width: 100%" :loading="loading" @click="submit">
            登录
          </el-button>
        </el-form>

        <el-divider>演示账号</el-divider>
        <div class="demo">
          <div class="demo-row" @click="fill('13900000001')">
            <el-tag type="warning" effect="light" size="small">商家</el-tag>
            <span>13900000001 / 123456</span>
          </div>
          <div class="demo-row" @click="fill('13700000001')">
            <el-tag type="danger" effect="light" size="small">管理员</el-tag>
            <span>13700000001 / 123456</span>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { authApi } from '@/api'
import { useUserStore } from '@/stores/user'

const router = useRouter()
const route = useRoute()
const store = useUserStore()

const formRef = ref(null)
const loading = ref(false)
const form = reactive({ phone: '', password: '', loginType: 'pwd' })

const rules = {
  phone: [
    { required: true, message: '请输入手机号', trigger: 'blur' },
    { pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }
  ],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

function fill(phone) {
  form.phone = phone
  form.password = '123456'
}

async function submit() {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch (e) {
    return
  }
  loading.value = true
  try {
    const data = await authApi.login({
      phone: form.phone,
      password: form.password,
      loginType: 'pwd'
    })
    // 后端角色值是裸的 MERCHANT / ADMIN（CommonConstants.ROLE_* = "MERCHANT"）
    if (data.role !== 'MERCHANT' && data.role !== 'ADMIN') {
      ElMessage.error('该账号不是商家或管理员，无法登录后台')
      return
    }
    store.setLogin(data)
    ElMessage.success('登录成功')
    const redirect = route.query.redirect
    if (redirect) {
      router.replace(redirect)
    } else {
      // 登录后直接进各自的工作台，省一步点击
      router.replace(data.role === 'ADMIN' ? '/admin/dashboard' : '/merchant/dashboard')
    }
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-wrap {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: radial-gradient(1200px 600px at 10% 0%, #ffe9dd 0%, #f2f3f5 45%, #eef1f6 100%);
  padding: 24px;
}

.login-card {
  display: flex;
  width: 860px;
  max-width: 100%;
  min-height: 480px;
  background: #fff;
  border-radius: 16px;
  overflow: hidden;
  box-shadow: 0 18px 48px rgba(31, 35, 41, 0.12);
}

.brand {
  width: 380px;
  flex: 0 0 380px;
  padding: 44px 36px;
  color: #fff;
  background: linear-gradient(150deg, #ff8f5a 0%, #f2601c 100%);
}

.brand .mark {
  width: 46px;
  height: 46px;
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.22);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 22px;
  font-weight: 600;
  margin-bottom: 22px;
}

.brand h1 {
  font-size: 24px;
  margin: 0 0 12px;
}

.brand p {
  margin: 0 0 26px;
  line-height: 1.8;
  color: rgba(255, 255, 255, 0.9);
  font-size: 13px;
}

.brand ul {
  margin: 0;
  padding-left: 18px;
  font-size: 13px;
  line-height: 2.2;
  color: rgba(255, 255, 255, 0.92);
}

.form-side {
  flex: 1;
  padding: 44px 40px;
}

.form-side h2 {
  margin: 0 0 6px;
  font-size: 20px;
}

.tip {
  margin: 0 0 22px;
  font-size: 13px;
}

.demo {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.demo-row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 10px;
  border: 1px dashed var(--line);
  border-radius: 8px;
  cursor: pointer;
  font-size: 13px;
  color: var(--ink-2);
  transition: all 0.15s;
}

.demo-row:hover {
  border-color: var(--brand);
  background: #fff9f5;
}

:deep(.el-divider__text) {
  color: var(--ink-3);
  font-size: 12px;
}
</style>
