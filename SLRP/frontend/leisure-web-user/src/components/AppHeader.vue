<template>
  <header class="header">
    <div class="header-inner">
      <router-link to="/" class="logo">
        <span class="logo-mark">闲</span>
        <span class="logo-text">闲时预约</span>
      </router-link>

      <nav class="nav">
        <router-link to="/" :class="{ active: route.path === '/' }">首页</router-link>
        <router-link to="/activities" :class="{ active: route.path.startsWith('/activit') }">体验项目</router-link>
        <router-link to="/venues" :class="{ active: route.path.startsWith('/venue') }">门店</router-link>
      </nav>

      <div class="search">
        <el-input
          v-model="keyword"
          placeholder="搜剧本杀、陶艺、射箭…"
          clearable
          @keyup.enter="doSearch"
        >
          <template #prefix>
            <el-icon><Search /></el-icon>
          </template>
          <template #append>
            <el-button @click="doSearch">搜索</el-button>
          </template>
        </el-input>
      </div>

      <div class="actions">
        <template v-if="store.isLogin">
          <el-badge :value="unread" :max="99" :hidden="unread === 0" class="bell-badge">
            <span class="bell" title="消息中心" @click="router.push('/notifications')">
              <el-icon :size="20"><Bell /></el-icon>
            </span>
          </el-badge>
          <el-dropdown trigger="click" @command="onCommand">
            <div class="user-chip">
              <el-avatar :size="28" :src="store.user?.avatar">
                {{ (store.user?.username || 'U').slice(0, 1) }}
              </el-avatar>
              <span class="user-name ellipsis">{{ store.user?.username || '用户' }}</span>
              <el-icon><ArrowDown /></el-icon>
            </div>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="orders">我的订单</el-dropdown-item>
                <el-dropdown-item command="reviews">我的评价</el-dropdown-item>
                <el-dropdown-item command="mine">个人中心</el-dropdown-item>
                <el-dropdown-item command="merchant/apply">商家入驻</el-dropdown-item>
                <el-dropdown-item command="logout" divided>退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </template>
        <template v-else>
          <el-button text @click="goLogin">登录</el-button>
          <el-button type="primary" round @click="goRegister">注册</el-button>
        </template>
      </div>
    </div>
  </header>
</template>

<script setup>
import { ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Bell } from '@element-plus/icons-vue'
import { useUserStore } from '@/stores/user'
import { notificationApi } from '@/api'

const route = useRoute()
const router = useRouter()
const store = useUserStore()
const keyword = ref(route.query.keyword || '')
const unread = ref(0)

watch(() => [store.isLogin, route.path], () => {
  if (!store.isLogin) {
    unread.value = 0
    return
  }
  notificationApi.unreadCount().then((n) => { unread.value = Number(n) || 0 }).catch(() => {})
}, { immediate: true })

function doSearch() {
  router.push({ path: '/activities', query: { keyword: keyword.value || undefined } })
}

function goLogin() {
  router.push({ path: '/login', query: { redirect: route.fullPath } })
}

function goRegister() {
  router.push({ path: '/login', query: { mode: 'register' } })
}

function onCommand(cmd) {
  if (cmd === 'logout') {
    store.logout()
    ElMessage.success('已退出登录')
    router.push('/')
    return
  }
  router.push('/' + cmd)
}
</script>

<style scoped>
.header {
  position: sticky;
  top: 0;
  z-index: 100;
  background: rgba(255, 255, 255, 0.92);
  backdrop-filter: blur(8px);
  border-bottom: 1px solid var(--line);
}

.header-inner {
  max-width: 1180px;
  margin: 0 auto;
  height: 64px;
  padding: 0 16px;
  display: flex;
  align-items: center;
  gap: 28px;
}

.logo {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}

.logo-mark {
  width: 32px;
  height: 32px;
  border-radius: 9px;
  background: linear-gradient(135deg, #ff9f45, var(--brand));
  color: #fff;
  display: grid;
  place-items: center;
  font-weight: 700;
  font-size: 17px;
}

.logo-text {
  font-size: 17px;
  font-weight: 700;
  letter-spacing: 0.5px;
}

.nav {
  display: flex;
  gap: 22px;
  font-size: 15px;
  color: var(--ink-2);
  flex-shrink: 0;
}

.nav a.active {
  color: var(--brand);
  font-weight: 600;
}

.search {
  flex: 1;
  max-width: 420px;
}

.actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}

.user-chip {
  display: flex;
  align-items: center;
  gap: 6px;
  cursor: pointer;
  padding: 4px 8px;
  border-radius: 20px;
  transition: background 0.15s;
}

.user-chip:hover {
  background: var(--bg);
}

.user-name {
  max-width: 80px;
  font-size: 14px;
}

.bell-badge {
  margin-right: 4px;
}

.bell {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  border-radius: 50%;
  cursor: pointer;
  color: var(--ink-2);
  transition: background 0.15s;
}

.bell:hover {
  background: var(--bg);
  color: var(--brand);
}

@media (max-width: 900px) {
  .nav,
  .search {
    display: none;
  }
}
</style>
