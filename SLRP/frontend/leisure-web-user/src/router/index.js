import { createRouter, createWebHistory } from 'vue-router'
import { useUserStore } from '@/stores/user'

const routes = [
  { path: '/', name: 'home', component: () => import('@/views/Home.vue'), meta: { title: '首页' } },
  { path: '/venues', name: 'venues', component: () => import('@/views/VenueList.vue'), meta: { title: '门店' } },
  { path: '/venue/:venueId', name: 'venueDetail', component: () => import('@/views/VenueDetail.vue'), meta: { title: '门店详情' } },
  { path: '/activities', name: 'activities', component: () => import('@/views/ActivityList.vue'), meta: { title: '体验项目' } },
  { path: '/activity/:activityId', name: 'activityDetail', component: () => import('@/views/ActivityDetail.vue'), meta: { title: '项目详情' } },
  { path: '/booking/:sessionId', name: 'booking', component: () => import('@/views/Booking.vue'), meta: { title: '确认订单', auth: true } },
  { path: '/orders', name: 'orders', component: () => import('@/views/OrderList.vue'), meta: { title: '我的订单', auth: true } },
  { path: '/order/:orderId', name: 'orderDetail', component: () => import('@/views/OrderDetail.vue'), meta: { title: '订单详情', auth: true } },
  { path: '/reviews', name: 'reviews', component: () => import('@/views/ReviewMine.vue'), meta: { title: '我的评价', auth: true } },
  { path: '/mine', name: 'mine', component: () => import('@/views/Mine.vue'), meta: { title: '个人中心', auth: true } },
  { path: '/notifications', name: 'notifications', component: () => import('@/views/Notifications.vue'), meta: { title: '消息中心', auth: true } },
  { path: '/merchant/apply', name: 'merchantApply', component: () => import('@/views/MerchantApply.vue'), meta: { title: '商家入驻', auth: true } },
  { path: '/login', name: 'login', component: () => import('@/views/Login.vue'), meta: { title: '登录' } },
  { path: '/:pathMatch(.*)*', redirect: '/' }
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior: () => ({ top: 0 })
})

router.beforeEach((to, from, next) => {
  document.title = to.meta.title ? `${to.meta.title} · 闲时预约` : '闲时 · 线下休闲体验预约'
  if (to.meta.auth && !useUserStore().isLogin) {
    next({ path: '/login', query: { redirect: to.fullPath } })
    return
  }
  next()
})

export default router
