<template>
  <div class="admin-layout">
    <aside class="admin-aside">
      <div class="admin-logo">
        <span class="mark">闲</span>
        <span>闲时预约后台</span>
      </div>
      <el-menu
        :default-active="activeMenu"
        background-color="#1d2129"
        text-color="#c9cdd4"
        active-text-color="#ff9a6b"
        router
        :unique-opened="false"
      >
        <template v-for="group in menuGroups" :key="group.name">
          <div class="menu-group-title">{{ group.name }}</div>
          <el-menu-item v-for="item in group.items" :key="item.path" :index="item.path">
            <el-icon><component :is="item.icon" /></el-icon>
            <span>{{ item.title }}</span>
          </el-menu-item>
        </template>
      </el-menu>
    </aside>

    <div class="admin-main">
      <header class="admin-header">
        <div class="crumb">
          <span class="muted">{{ currentGroup }}</span>
          <span v-if="currentGroup" style="margin: 0 6px">/</span>
          <span>{{ currentTitle }}</span>
        </div>
        <div class="user-area">
          <el-tag v-if="store.isAdmin" type="danger" effect="light" size="small">平台管理员</el-tag>
          <el-tag v-else-if="store.isMerchant" type="warning" effect="light" size="small">商家</el-tag>
          <span class="muted" v-if="store.user">{{ store.user.nickname || store.user.username }}</span>
          <el-dropdown @command="onCommand">
            <el-avatar :size="30" :src="store.user && store.user.avatar ? store.user.avatar : ''">
              {{ (store.user && (store.user.nickname || store.user.username) || 'U').slice(0, 1) }}
            </el-avatar>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="portal">切换门户</el-dropdown-item>
                <el-dropdown-item command="logout" divided>退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>

      <main class="admin-body">
        <router-view v-slot="{ Component }">
          <transition name="fade" mode="out-in">
            <component :is="Component" />
          </transition>
        </router-view>
      </main>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { useUserStore } from '@/stores/user'

const store = useUserStore()
const route = useRoute()
const router = useRouter()

const MERCHANT_MENU = [
  { path: '/merchant/dashboard', title: '经营看板', icon: 'DataLine' },
  { path: '/merchant/venues', title: '门店管理', icon: 'Shop' },
  { path: '/merchant/activities', title: '体验项目', icon: 'Grid' },
  { path: '/merchant/sessions', title: '场次排期', icon: 'Calendar' },
  { path: '/merchant/orders', title: '订单管理', icon: 'Tickets' },
  { path: '/merchant/refunds', title: '退款审核', icon: 'RefreshLeft' },
  { path: '/merchant/reviews', title: '评价管理', icon: 'ChatLineSquare' },
  { path: '/merchant/verify', title: '核销台', icon: 'Postcard' }
]

const ADMIN_MENU = [
  { path: '/admin/dashboard', title: '平台总览', icon: 'DataAnalysis' },
  { path: '/admin/merchants', title: '商家入驻审核', icon: 'Stamp' },
  { path: '/admin/venues', title: '门店巡检', icon: 'OfficeBuilding' },
  { path: '/admin/activities', title: '项目巡检', icon: 'Files' },
  { path: '/admin/orders', title: '全平台订单', icon: 'List' },
  { path: '/admin/refunds', title: '退款仲裁', icon: 'Money' },
  { path: '/admin/reviews', title: '评价审核', icon: 'ChatDotSquare' },
  { path: '/admin/users', title: '用户管理', icon: 'User' },
  { path: '/admin/refund-rules', title: '退改规则', icon: 'SetUp' },
  { path: '/admin/categories', title: '品类字典', icon: 'Collection' },
  { path: '/admin/coupons', title: '优惠券管理', icon: 'Ticket' }
]

/**
 * 菜单按角色动态渲染。
 * 管理员额外看到「商家中心」只读入口是不必要的复杂度，这里直接互斥：
 * 管理员看运营菜单，商家看经营菜单，避免误点到自己无权调用的接口。
 */
const menuGroups = computed(() => {
  if (store.isAdmin) {
    return [{ name: '平台运营', items: ADMIN_MENU }]
  }
  if (store.isMerchant) {
    return [{ name: '商家中心', items: MERCHANT_MENU }]
  }
  return []
})

const activeMenu = computed(() => route.path)
const currentTitle = computed(() => route.meta.title || '工作台')
const currentGroup = computed(() => route.meta.group || '')

async function onCommand(cmd) {
  if (cmd === 'portal') {
    router.push('/portal')
    return
  }
  if (cmd === 'logout') {
    try {
      await ElMessageBox.confirm('确定退出登录吗？', '提示', { type: 'warning' })
    } catch (e) {
      return
    }
    store.logout()
    router.replace('/login')
  }
}
</script>

<style scoped>
.menu-group-title {
  padding: 14px 20px 6px;
  font-size: 12px;
  color: #6b7280;
  letter-spacing: 0.5px;
}

.fade-enter-active,
.fade-leave-active {
  transition: opacity 0.16s ease;
}

.fade-enter-from,
.fade-leave-to {
  opacity: 0;
}

:deep(.el-menu) {
  border-right: none;
}
</style>
