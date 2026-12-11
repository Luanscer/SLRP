import { defineStore } from 'pinia'
import { ref, computed } from 'vue'

/**
 * 用户登录态。
 * 用 localStorage 持久化，刷新页面不掉登录；
 * 注意这里只存 token 与展示用的基本信息，真实权限永远由后端根据 token 判断，
 * 前端 v-if 藏按钮只是体验优化，不能当安全边界。
 */
export const useUserStore = defineStore('user', () => {
  const token = ref(localStorage.getItem('slrp_token') || '')
  const user = ref(JSON.parse(localStorage.getItem('slrp_user') || 'null'))

  const isLogin = computed(() => !!token.value)

  function setLogin(data) {
    token.value = data.token
    user.value = {
      userId: data.userId,
      username: data.username,
      phone: data.phone,
      avatar: data.avatar,
      role: data.role,
      merchantId: data.merchantId,
      memberLevel: data.memberLevel,
      discount: data.discount
    }
    localStorage.setItem('slrp_token', data.token)
    localStorage.setItem('slrp_user', JSON.stringify(user.value))
  }

  function setUser(u) {
    user.value = { ...user.value, ...u }
    localStorage.setItem('slrp_user', JSON.stringify(user.value))
  }

  function logout() {
    token.value = ''
    user.value = null
    localStorage.removeItem('slrp_token')
    localStorage.removeItem('slrp_user')
  }

  return { token, user, isLogin, setLogin, setUser, logout }
})
