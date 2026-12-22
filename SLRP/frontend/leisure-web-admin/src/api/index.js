import axios from 'axios'
import { ElMessage } from 'element-plus'

const http = axios.create({
  baseURL: '/api',
  timeout: 20000
})

/** 会话失效时的统一处理（抽出来便于防抖，避免并发请求弹多次提示） */
let redirecting = false

function toLogin() {
  if (redirecting) return
  redirecting = true
  localStorage.removeItem('slrp_admin_token')
  localStorage.removeItem('slrp_admin_user')
  ElMessage.warning('登录状态已失效，请重新登录')
  const redirect = encodeURIComponent(location.pathname + location.search)
  setTimeout(() => {
    location.href = `/login?redirect=${redirect}`
    redirecting = false
  }, 300)
}

http.interceptors.request.use((config) => {
  const token = localStorage.getItem('slrp_admin_token')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

http.interceptors.response.use(
  (resp) => {
    const body = resp.data
    // 后端统一返回体：{ code, message, data }
    if (body && typeof body.code === 'number') {
      if (body.code === 0) {
        return body.data
      }
      if (body.code === 10002) {
        toLogin()
        return Promise.reject(new Error(body.message || '未登录'))
      }
      ElMessage.error(body.message || '请求失败')
      return Promise.reject(new Error(body.message || '请求失败'))
    }
    return body
  },
  (err) => {
    const status = err.response ? err.response.status : 0
    if (status === 401 || status === 403) {
      // 网关层拦截直接返回 HTTP 状态码，没有业务体
      if (status === 401) {
        toLogin()
      } else {
        ElMessage.error('没有访问权限')
      }
    } else if (status === 429) {
      ElMessage.warning('操作太频繁，请稍后再试')
    } else {
      ElMessage.error(err.message || '网络异常')
    }
    return Promise.reject(err)
  }
)

/* ==================== 登录 / 账号 ==================== */

export const authApi = {
  login: (data) => http.post('/user/auth/login', data),
  profile: () => http.get('/user/user/profile')
}

/* ==================== 商家端：门店 ==================== */

export const merchantVenueApi = {
  list: (params) => http.get('/venue/merchant/venue/list', { params }),
  detail: (venueId) => http.get(`/venue/merchant/venue/${venueId}`),
  save: (data) => http.post('/venue/merchant/venue/save', data),
  changeStatus: (venueId, status) =>
    http.put(`/venue/merchant/venue/${venueId}/status`, null, { params: { status } })
}

/* ==================== 商家端：项目 ==================== */

export const merchantActivityApi = {
  list: (params) => http.get('/venue/merchant/activity/list', { params }),
  detail: (activityId) => http.get(`/venue/merchant/activity/${activityId}`),
  save: (data) => http.post('/venue/merchant/activity/save', data),
  changeStatus: (activityId, status) =>
    http.put(`/venue/merchant/activity/${activityId}/status`, null, { params: { status } })
}

/* ==================== 商家端：场次排期 ==================== */

export const merchantSessionApi = {
  list: (params) => http.get('/venue/merchant/session/list', { params }),
  save: (data) => http.post('/venue/merchant/session/save', data),
  close: (sessionId) => http.put(`/venue/merchant/session/${sessionId}/close`),
  templateList: (activityId) =>
    http.get('/venue/merchant/session/template/list', { params: { activityId } }),
  saveTemplate: (data) => http.post('/venue/merchant/session/template/save', data),
  deleteTemplate: (templateId) => http.delete(`/venue/merchant/session/template/${templateId}`),
  generate: (params) => http.post('/venue/merchant/session/generate', null, { params })
}

/* ==================== 商家端：订单 / 退款 / 核销 / 看板 ==================== */

export const merchantOrderApi = {
  page: (params) => http.get('/order/merchant/order/page', { params }),
  detail: (orderId) => http.get(`/order/merchant/order/${orderId}`),
  refundPage: (params) => http.get('/order/merchant/order/refund/page', { params }),
  auditRefund: (refundId, params) =>
    http.post(`/order/merchant/order/refund/${refundId}/audit`, null, { params }),
  dashboard: () => http.get('/order/merchant/order/dashboard')
}

/* ==================== 商家端：评价管理 ==================== */

export const merchantReviewApi = {
  page: (params) => http.get('/order/merchant/review/page', { params }),
  pendingCount: (params) => http.get('/order/merchant/review/pending-count', { params }),
  reply: (reviewId, params) =>
    http.post(`/order/merchant/review/${reviewId}/reply`, null, { params })
}

/* ==================== 核销 ==================== */

export const verifyApi = {
  preview: (verifyCode) => http.get('/order/verify/preview', { params: { verifyCode } }),
  verifyByCode: (params) => http.post('/order/verify/code', null, { params }),
  verifyByOrderNo: (params) => http.post('/order/verify/order-no', null, { params }),
  records: (params) => http.get('/order/verify/records', { params }),
  pending: (params) => http.get('/order/verify/pending', { params })
}

/* ==================== 管理员：商家审核 ==================== */

export const adminMerchantApi = {
  page: (params) => http.get('/venue/admin/merchant/page', { params }),
  audit: (merchantId, params) =>
    http.post(`/venue/admin/merchant/${merchantId}/audit`, null, { params })
}

/* ==================== 管理员：平台门店与项目 ==================== */

export const adminVenueApi = {
  venuePage: (params) => http.get('/venue/admin/venue/page', { params }),
  offlineVenue: (venueId) => http.put(`/venue/admin/venue/${venueId}/offline`),
  activityPage: (params) => http.get('/venue/admin/activity/page', { params }),
  offlineActivity: (activityId) => http.put(`/venue/admin/activity/${activityId}/offline`),
  refundRuleList: (params) => http.get('/venue/admin/refund-rule/list', { params }),
  saveRefundRule: (data) => http.post('/venue/admin/refund-rule/save', data)
}

/* ==================== 管理员：用户 ==================== */

export const adminUserApi = {
  page: (params) => http.get('/user/admin/user/page', { params }),
  changeStatus: (userId, status) =>
    http.put(`/user/admin/user/${userId}/status`, null, { params: { status } })
}

/* ==================== 管理员：订单 / 退款仲裁 / 评价 / 总览 ==================== */

export const adminOrderApi = {
  page: (params) => http.get('/order/admin/order/page', { params }),
  detail: (orderId) => http.get(`/order/admin/order/${orderId}`),
  refundPage: (params) => http.get('/order/admin/order/refund/page', { params }),
  auditRefund: (refundId, params) =>
    http.post(`/order/admin/order/refund/${refundId}/audit`, null, { params }),
  reviewPage: (params) => http.get('/order/admin/order/review/page', { params }),
  replyReview: (reviewId, params) =>
    http.post(`/order/admin/order/review/${reviewId}/reply`, null, { params }),
  changeReviewStatus: (reviewId, status) =>
    http.put(`/order/admin/order/review/${reviewId}/status`, null, { params: { status } }),
  overview: (params) => http.get('/order/admin/order/overview', { params })
}

/* ==================== 管理员：优惠券模板 ==================== */

export const adminCouponApi = {
  page: (params) => http.get('/user/admin/coupon/page', { params }),
  detail: (id) => http.get(`/user/admin/coupon/${id}`),
  save: (data) => http.post('/user/admin/coupon/save', data),
  changeStatus: (id, status) =>
    http.put(`/user/admin/coupon/${id}/status`, null, { params: { status } }),
  remove: (id) => http.delete(`/user/admin/coupon/${id}`)
}

/* ==================== 品类字典（商家与管理员都要用） ==================== */

export const categoryApi = {
  list: (params) => http.get('/venue/category/list', { params }),
  all: () => http.get('/venue/category/all'),
  save: (data) => http.post('/venue/category/save', data),
  remove: (categoryId) => http.delete(`/venue/category/${categoryId}`)
}

/* ==================== 商家入驻申请 ==================== */

export const merchantApplyApi = {
  apply: (data) => http.post('/venue/merchant/apply', data),
  mine: () => http.get('/venue/merchant/apply/mine')
}

export default http
