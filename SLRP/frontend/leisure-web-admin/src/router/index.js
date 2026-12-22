import { createRouter, createWebHistory } from 'vue-router'

/**
 * 商家端（B）与管理员端（A）共用一套 Layout：
 * 路由上标 meta.role 标注归属，登录后按角色进默认首页，菜单也按角色过滤。
 * 真正的权限边界在服务端（网关 + @RequireRole），前端过滤只是体验优化。
 */
const routes = [
  {
    path: '/login',
    name: 'login',
    component: () => import('@/views/Login.vue'),
    meta: { title: '登录', public: true }
  },
  {
    path: '/',
    component: () => import('@/layout/AdminLayout.vue'),
    redirect: '/portal',
    children: [
      /* ---------- 商家端 ---------- */
      {
        path: 'merchant/dashboard',
        name: 'merchant-dashboard',
        component: () => import('@/views/merchant/Dashboard.vue'),
        meta: { title: '经营看板', role: 'MERCHANT', group: '商家中心' }
      },
      {
        path: 'merchant/venues',
        name: 'merchant-venues',
        component: () => import('@/views/merchant/VenueManage.vue'),
        meta: { title: '门店管理', role: 'MERCHANT', group: '商家中心' }
      },
      {
        path: 'merchant/activities',
        name: 'merchant-activities',
        component: () => import('@/views/merchant/ActivityManage.vue'),
        meta: { title: '体验项目', role: 'MERCHANT', group: '商家中心' }
      },
      {
        path: 'merchant/sessions',
        name: 'merchant-sessions',
        component: () => import('@/views/merchant/SessionManage.vue'),
        meta: { title: '场次排期', role: 'MERCHANT', group: '商家中心' }
      },
      {
        path: 'merchant/orders',
        name: 'merchant-orders',
        component: () => import('@/views/merchant/OrderManage.vue'),
        meta: { title: '订单管理', role: 'MERCHANT', group: '商家中心' }
      },
      {
        path: 'merchant/refunds',
        name: 'merchant-refunds',
        component: () => import('@/views/merchant/RefundAudit.vue'),
        meta: { title: '退款审核', role: 'MERCHANT', group: '商家中心' }
      },
      {
        path: 'merchant/reviews',
        name: 'merchant-reviews',
        component: () => import('@/views/merchant/ReviewManage.vue'),
        meta: { title: '评价管理', role: 'MERCHANT', group: '商家中心' }
      },
      {
        path: 'merchant/verify',
        name: 'merchant-verify',
        component: () => import('@/views/merchant/VerifyDesk.vue'),
        meta: { title: '核销台', role: 'MERCHANT', group: '商家中心' }
      },

      /* ---------- 管理员端 ---------- */
      {
        path: 'admin/dashboard',
        name: 'admin-dashboard',
        component: () => import('@/views/admin/Dashboard.vue'),
        meta: { title: '平台总览', role: 'ADMIN', group: '平台运营' }
      },
      {
        path: 'admin/merchants',
        name: 'admin-merchants',
        component: () => import('@/views/admin/MerchantAudit.vue'),
        meta: { title: '商家入驻审核', role: 'ADMIN', group: '平台运营' }
      },
      {
        path: 'admin/venues',
        name: 'admin-venues',
        component: () => import('@/views/admin/VenueInspect.vue'),
        meta: { title: '门店巡检', role: 'ADMIN', group: '平台运营' }
      },
      {
        path: 'admin/activities',
        name: 'admin-activities',
        component: () => import('@/views/admin/ActivityInspect.vue'),
        meta: { title: '项目巡检', role: 'ADMIN', group: '平台运营' }
      },
      {
        path: 'admin/orders',
        name: 'admin-orders',
        component: () => import('@/views/admin/OrderManage.vue'),
        meta: { title: '全平台订单', role: 'ADMIN', group: '平台运营' }
      },
      {
        path: 'admin/refunds',
        name: 'admin-refunds',
        component: () => import('@/views/admin/RefundArbitration.vue'),
        meta: { title: '退款仲裁', role: 'ADMIN', group: '平台运营' }
      },
      {
        path: 'admin/reviews',
        name: 'admin-reviews',
        component: () => import('@/views/admin/ReviewAudit.vue'),
        meta: { title: '评价审核', role: 'ADMIN', group: '平台运营' }
      },
      {
        path: 'admin/users',
        name: 'admin-users',
        component: () => import('@/views/admin/UserManage.vue'),
        meta: { title: '用户管理', role: 'ADMIN', group: '平台运营' }
      },
      {
        path: 'admin/refund-rules',
        name: 'admin-refund-rules',
        component: () => import('@/views/admin/RefundRuleManage.vue'),
        meta: { title: '退改规则', role: 'ADMIN', group: '平台运营' }
      },
      {
        path: 'admin/categories',
        name: 'admin-categories',
        component: () => import('@/views/admin/CategoryManage.vue'),
        meta: { title: '品类字典', role: 'ADMIN', group: '平台运营' }
      },
      {
        path: 'admin/coupons',
        name: 'admin-coupons',
        component: () => import('@/views/admin/CouponManage.vue'),
        meta: { title: '优惠券管理', role: 'ADMIN', group: '平台运营' }
      },

      /* ---------- 角色门户（决定登录后去哪） ---------- */
      {
        path: 'portal',
        name: 'portal',
        component: () => import('@/views/Portal.vue'),
        meta: { title: '工作台' }
      },
      {
        path: 'forbidden',
        name: 'forbidden',
        component: () => import('@/views/Forbidden.vue'),
        meta: { title: '无权访问', public: true }
      }
    ]
  },
  {
    // 兜底：未知路径回门户，避免后台出现空白页
    path: '/:pathMatch(.*)*',
    redirect: '/portal'
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach((to) => {
  document.title = (to.meta.title ? to.meta.title + ' · ' : '') + '闲时预约后台'

  const token = localStorage.getItem('slrp_admin_token')
  if (to.meta.public) {
    return true
  }
  if (!token) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }

  // 角色不匹配时挡住页面（菜单已隐藏，这里防的是手敲 URL）
  const raw = localStorage.getItem('slrp_admin_user')
  const user = raw ? JSON.parse(raw) : null
  if (to.meta.role && user && user.role !== to.meta.role && user.role !== 'ADMIN') {
    return { path: '/forbidden' }
  }
  return true
})

export default router
