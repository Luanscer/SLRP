<template>
  <div class="login-page">
    <div class="login-wrap">
      <div class="brand-side">
        <div class="b-mark">闲</div>
        <h1>闲时预约</h1>
        <p>把周末交给一场好体验</p>
        <ul class="b-points">
          <li>✓ 场次实时余量，抢到就是你的</li>
          <li>✓ 到场出示核销码，一秒入场</li>
          <li>✓ 阶梯退改，开场前 24 小时免费退</li>
        </ul>
      </div>

      <div class="form-side">
        <el-segmented v-model="mode" :options="modeOptions" class="mode-switch" block />

        <!-- 登录 -->
        <el-form v-if="mode === 'login'" :model="loginForm" class="form">
          <el-form-item>
            <el-input v-model="loginForm.phone" placeholder="手机号" size="large" maxlength="11">
              <template #prefix><el-icon><Iphone /></el-icon></template>
            </el-input>
          </el-form-item>

          <el-form-item v-if="loginForm.loginType === 'pwd'">
            <el-input
              v-model="loginForm.password"
              type="password"
              placeholder="密码"
              size="large"
              show-password
              @keyup.enter="doLogin"
            >
              <template #prefix><el-icon><Lock /></el-icon></template>
            </el-input>
          </el-form-item>

          <el-form-item v-else>
            <div class="code-row">
              <el-input
                v-model="loginForm.code"
                placeholder="验证码"
                size="large"
                maxlength="6"
                @keyup.enter="doLogin"
              >
                <template #prefix><el-icon><Message /></el-icon></template>
              </el-input>
              <el-button size="large" :disabled="counting > 0" @click="sendCode('login')">
                {{ counting > 0 ? `${counting}s` : '获取验证码' }}
              </el-button>
            </div>
          </el-form-item>

          <div class="switch-line">
            <el-link type="primary" :underline="false" @click="toggleLoginType">
              {{ loginForm.loginType === 'pwd' ? '改用验证码登录' : '改用密码登录' }}
            </el-link>
          </div>

          <el-button type="primary" size="large" class="submit" :loading="loading" @click="doLogin">
            登录
          </el-button>
          <p class="tip muted">
            演示账号：13800000001 / 密码 123456，验证码固定 123456
          </p>
        </el-form>

        <!-- 注册 -->
        <el-form v-else :model="regForm" class="form">
          <el-form-item>
            <el-input v-model="regForm.phone" placeholder="手机号" size="large" maxlength="11">
              <template #prefix><el-icon><Iphone /></el-icon></template>
            </el-input>
          </el-form-item>
          <el-form-item>
            <div class="code-row">
              <el-input v-model="regForm.code" placeholder="验证码" size="large" maxlength="6">
                <template #prefix><el-icon><Message /></el-icon></template>
              </el-input>
              <el-button size="large" :disabled="counting > 0" @click="sendCode('register')">
                {{ counting > 0 ? `${counting}s` : '获取验证码' }}
              </el-button>
            </div>
          </el-form-item>
          <el-form-item>
            <el-input v-model="regForm.username" placeholder="昵称" size="large" maxlength="20">
              <template #prefix><el-icon><User /></el-icon></template>
            </el-input>
          </el-form-item>
          <el-form-item>
            <el-input
              v-model="regForm.password"
              type="password"
              placeholder="密码（6-20 位）"
              size="large"
              show-password
            >
              <template #prefix><el-icon><Lock /></el-icon></template>
            </el-input>
          </el-form-item>
          <el-button type="primary" size="large" class="submit" :loading="loading" @click="doRegister">
            注册并登录
          </el-button>
          <p class="tip muted">注册即表示同意平台服务条款与退改规则</p>
        </el-form>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onUnmounted, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { authApi } from '@/api'
import { useUserStore } from '@/stores/user'

const route = useRoute()
const router = useRouter()
const store = useUserStore()

const modeOptions = [
  { label: '登录', value: 'login' },
  { label: '注册', value: 'register' }
]
const mode = ref(route.query.mode === 'register' ? 'register' : 'login')
const loading = ref(false)
const counting = ref(0)
let timer = null

const loginForm = reactive({
  phone: '',
  password: '',
  code: '',
  loginType: 'pwd'
})

const regForm = reactive({
  phone: '',
  code: '',
  username: '',
  password: ''
})

function toggleLoginType() {
  loginForm.loginType = loginForm.loginType === 'pwd' ? 'sms' : 'pwd'
}

function startCountdown() {
  counting.value = 60
  clearInterval(timer)
  timer = setInterval(() => {
    counting.value -= 1
    if (counting.value <= 0) clearInterval(timer)
  }, 1000)
}

async function sendCode(scene) {
  const phone = scene === 'login' ? loginForm.phone : regForm.phone
  if (!/^1[3-9]\d{9}$/.test(phone)) {
    ElMessage.warning('请先填写正确的手机号')
    return
  }
  await authApi.sendCode(phone, scene)
  ElMessage.success('验证码已发送（演示环境固定 123456）')
  startCountdown()
}

function afterLogin(data) {
  store.setLogin(data)
  ElMessage.success(`欢迎回来，${data.username || '用户'}`)
  const redirect = route.query.redirect
  router.replace(redirect || '/')
}

async function doLogin() {
  if (!/^1[3-9]\d{9}$/.test(loginForm.phone)) {
    ElMessage.warning('请填写正确的手机号')
    return
  }
  if (loginForm.loginType === 'pwd' && !loginForm.password) {
    ElMessage.warning('请输入密码')
    return
  }
  if (loginForm.loginType === 'sms' && !loginForm.code) {
    ElMessage.warning('请输入验证码')
    return
  }
  loading.value = true
  try {
    const data = await authApi.login({
      phone: loginForm.phone,
      password: loginForm.loginType === 'pwd' ? loginForm.password : undefined,
      code: loginForm.loginType === 'sms' ? loginForm.code : undefined,
      loginType: loginForm.loginType
    })
    afterLogin(data)
  } finally {
    loading.value = false
  }
}

async function doRegister() {
  if (!/^1[3-9]\d{9}$/.test(regForm.phone)) {
    ElMessage.warning('请填写正确的手机号')
    return
  }
  if (!regForm.code) {
    ElMessage.warning('请输入验证码')
    return
  }
  if (!regForm.username.trim()) {
    ElMessage.warning('请填写昵称')
    return
  }
  if (!regForm.password || regForm.password.length < 6) {
    ElMessage.warning('密码至少 6 位')
    return
  }
  loading.value = true
  try {
    const data = await authApi.register({
      phone: regForm.phone,
      code: regForm.code,
      username: regForm.username,
      password: regForm.password
    })
    afterLogin(data)
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  if (store.isLogin) router.replace('/')
})

onUnmounted(() => clearInterval(timer))
</script>

<style scoped>
.login-page {
  min-height: calc(100vh - 64px);
  display: grid;
  place-items: center;
  padding: 40px 16px;
  background: linear-gradient(135deg, #fff7f2 0%, #f7f8fa 60%);
}

.login-wrap {
  display: flex;
  width: 860px;
  max-width: 100%;
  background: #fff;
  border-radius: 18px;
  overflow: hidden;
  box-shadow: 0 18px 50px rgba(31, 35, 41, 0.12);
}

.brand-side {
  width: 360px;
  flex-shrink: 0;
  padding: 48px 36px;
  background: linear-gradient(150deg, #ff9f45, #ff7a45 60%, #f7685b);
  color: #fff;
}

.b-mark {
  width: 46px;
  height: 46px;
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.22);
  display: grid;
  place-items: center;
  font-size: 24px;
  font-weight: 700;
  margin-bottom: 20px;
}

.brand-side h1 {
  font-size: 26px;
  margin: 0 0 8px;
}

.brand-side p {
  margin: 0 0 32px;
  opacity: 0.9;
  font-size: 14px;
}

.b-points {
  list-style: none;
  padding: 0;
  margin: 0;
  display: flex;
  flex-direction: column;
  gap: 14px;
  font-size: 13px;
  opacity: 0.95;
}

.form-side {
  flex: 1;
  padding: 40px 44px;
}

.mode-switch {
  margin-bottom: 26px;
}

.form {
  display: flex;
  flex-direction: column;
}

.code-row {
  display: flex;
  gap: 10px;
  width: 100%;
}

.code-row .el-input {
  flex: 1;
}

.switch-line {
  margin: -6px 0 18px;
  font-size: 13px;
}

.submit {
  width: 100%;
}

.tip {
  text-align: center;
  margin: 14px 0 0;
  font-size: 12px;
  line-height: 1.7;
}

@media (max-width: 820px) {
  .brand-side {
    display: none;
  }
  .form-side {
    padding: 28px 22px;
  }
}
</style>
