import axios from 'axios'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/stores/user'
import router from '@/router'

/**
 * 统一 axios 实例。
 * 所有请求走 /api 前缀，开发期由 vite 代理到网关 8080，生产期由 nginx 转发。
 * 这样前端代码里不出现任何主机地址，换环境只改代理配置。
 */
const http = axios.create({
  baseURL: '/api',
  timeout: 15000
})

http.interceptors.request.use((config) => {
  const store = useUserStore()
  if (store.token) {
    config.headers.Authorization = `Bearer ${store.token}`
  }
  return config
})

http.interceptors.response.use(
  (response) => {
    const body = response.data
    // 后端统一返回 { code, message, data, success }
    if (body && typeof body.code === 'number') {
      if (body.code === 0) {
        return body.data
      }
      // 10002 未登录 / 令牌过期：清掉本地状态并跳登录
      if (body.code === 10002) {
        const store = useUserStore()
        store.logout()
        if (router.currentRoute.value.path !== '/login') {
          router.push({ path: '/login', query: { redirect: router.currentRoute.value.fullPath } })
        }
      }
      // config.silent：调用方自己处理错误，不弹全局提示（如「尚未提交入驻申请」属正常空态）
      if (!response.config?.silent) {
        ElMessage.error(body.message || '请求失败')
      }
      return Promise.reject(new Error(body.message || '请求失败'))
    }
    return body
  },
  (error) => {
    const status = error.response?.status
    const message = error.response?.data?.message
    if (status === 401) {
      const store = useUserStore()
      store.logout()
      ElMessage.error(message || '请先登录')
      if (router.currentRoute.value.path !== '/login') {
        router.push({ path: '/login', query: { redirect: router.currentRoute.value.fullPath } })
      }
    } else if (status === 429) {
      ElMessage.warning('操作太频繁，请稍后再试')
    } else if (status === 403) {
      ElMessage.error(message || '无访问权限')
    } else {
      ElMessage.error(message || '网络异常，请稍后重试')
    }
    return Promise.reject(error)
  }
)

export default http

/* ---------------- 接口定义，按业务域分组，避免组件里散落 URL 字符串 ---------------- */

export const authApi = {
  sendCode: (phone, scene = 'register') => http.post('/user/auth/code', { phone, scene }),
  register: (data) => http.post('/user/auth/register', data),
  login: (data) => http.post('/user/auth/login', data)
}

export const userApi = {
  profile: () => http.get('/user/user/profile'),
  updateProfile: (data) => http.put('/user/user/profile', data),
  changePassword: (data) => http.post('/user/user/password', data),
  cancelAccount: (data) => http.post('/user/user/cancel', data)
}

export const venueApi = {
  categories: () => http.get('/venue/category/list'),
  page: (params) => http.get('/venue/venue/page', { params }),
  detail: (venueId, params) => http.get(`/venue/venue/${venueId}`, { params }),
  activities: (venueId) => http.get(`/venue/venue/${venueId}/activities`)
}

export const activityApi = {
  page: (params) => http.get('/venue/activity/page', { params }),
  detail: (activityId) => http.get(`/venue/activity/${activityId}`),
  calendar: (activityId, days = 14) => http.get(`/venue/activity/${activityId}/calendar`, { params: { days } }),
  refundRule: (activityId) => http.get(`/venue/activity/${activityId}/refund-rule`),
  reviews: (activityId, params) => http.get(`/order/review/activity/${activityId}`, { params })
}

export const orderApi = {
  preview: (params) => http.get('/order/order/preview', { params }),
  create: (data) => http.post('/order/order', data),
  page: (params) => http.get('/order/order/page', { params }),
  detail: (orderId) => http.get(`/order/order/${orderId}`),
  cancel: (orderId, reason) => http.put(`/order/order/${orderId}/cancel`, null, { params: { reason } }),
  pay: (orderId) => http.post(`/order/pay/${orderId}`),
  payCallback: (paymentNo) => http.post('/order/pay/callback', { paymentNo, tradeNo: 'MOCK' + Date.now() }),
  applyRefund: (orderId, data) => http.post(`/order/refund/${orderId}/apply`, data),
  refundPage: (params) => http.get('/order/refund/page', { params }),
  createReview: (data) => http.post('/order/review', data),
  updateReview: (reviewId, data) => http.put(`/order/review/${reviewId}`, data),
  followUpReview: (reviewId, data) => http.post(`/order/review/${reviewId}/follow-up`, data),
  myReviews: (params) => http.get('/order/review/mine', { params })
}

export const couponApi = {
  available: (params) => http.get('/user/coupon/available', { params }),
  receive: (couponId) => http.post(`/user/coupon/${couponId}/receive`),
  mine: (params) => http.get('/user/coupon/mine', { params }),
  preview: (params) => http.get('/user/coupon/preview', { params })
}

export const favoriteApi = {
  toggle: (activityId) => http.post(`/user/favorite/${activityId}/toggle`),
  status: (activityId) => http.get(`/user/favorite/${activityId}/status`),
  page: (params) => http.get('/user/favorite/page', { params }),
  recordBrowse: (activityId, venueId) => http.put(`/user/favorite/browse/${activityId}`, null, { params: { venueId } }),
  recentBrowse: (limit = 10) => http.get('/user/favorite/browse/recent', { params: { limit } }),
  clearBrowse: () => http.delete('/user/favorite/browse')
}

export const reminderApi = {
  subscribe: (activityId, remindDate) => http.post('/user/reminder/subscribe', null, { params: { activityId, remindDate } }),
  cancel: (activityId, remindDate) => http.delete('/user/reminder/subscribe', { params: { activityId, remindDate } }),
  dates: (activityId) => http.get('/user/reminder/dates', { params: { activityId } })
}

export const notificationApi = {
  unreadCount: () => http.get('/user/notification/unread-count'),
  page: (params) => http.get('/user/notification/page', { params }),
  markRead: (id) => http.put(`/user/notification/${id}/read`),
  markAllRead: () => http.put('/user/notification/read-all')
}

export const merchantApplyApi = {
  apply: (data) => http.post('/venue/merchant/apply', data),
  // 尚未提交过申请时后端返回 30010，属正常空态，不弹错误提示
  mine: () => http.get('/venue/merchant/apply/mine', { silent: true })
}

