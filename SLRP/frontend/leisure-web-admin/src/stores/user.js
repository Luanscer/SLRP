import { defineStore } from 'pinia'
import { ref, computed } from 'vue'

const TOKEN_KEY = 'slrp_admin_token'
const USER_KEY = 'slrp_admin_user'

export const useUserStore = defineStore('user', () => {
  const token = ref(localStorage.getItem(TOKEN_KEY) || '')
  const user = ref(JSON.parse(localStorage.getItem(USER_KEY) || 'null'))

  const isLogin = computed(() => !!token.value)
  const role = computed(() => (user.value ? user.value.role : ''))
  // 商家端与管理员端共用一套布局，菜单按角色动态渲染。
  // 后端角色值是裸的 MERCHANT / ADMIN（CommonConstants.ROLE_* = "MERCHANT" 等），
  // 不是 Spring Security 的 ROLE_ 前缀写法，写错会导致菜单与路由守卫全部失效。
  const isAdmin = computed(() => role.value === 'ADMIN')
  const isMerchant = computed(() => role.value === 'MERCHANT')

  function setLogin(data) {
    token.value = data.token
    user.value = {
      userId: data.userId,
      username: data.username,
      nickname: data.nickname,
      phone: data.phone,
      avatar: data.avatar,
      role: data.role,
      merchantId: data.merchantId,
      memberLevel: data.memberLevel
    }
    localStorage.setItem(TOKEN_KEY, token.value)
    localStorage.setItem(USER_KEY, JSON.stringify(user.value))
  }

  function setUser(data) {
    user.value = { ...(user.value || {}), ...data }
    localStorage.setItem(USER_KEY, JSON.stringify(user.value))
  }

  function logout() {
    token.value = ''
    user.value = null
    localStorage.removeItem(TOKEN_KEY)
    localStorage.removeItem(USER_KEY)
  }

  return { token, user, isLogin, role, isAdmin, isMerchant, setLogin, setUser, logout }
})
