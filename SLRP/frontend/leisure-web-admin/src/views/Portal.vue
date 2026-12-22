<template>
  <div class="portal">
    <div class="hello">
      <h2>你好，{{ store.user ? store.user.nickname || store.user.username : '用户' }}</h2>
      <p class="muted">
        <template v-if="store.isAdmin">你是平台管理员，负责商家审核、平台巡检与订单仲裁。</template>
        <template v-else-if="store.isMerchant">你是商家，负责门店、项目、场次与到店核销。</template>
        <template v-else>当前账号未开通后台权限。</template>
      </p>
    </div>

    <div class="entry-grid">
      <div
        v-for="entry in entries"
        :key="entry.path"
        class="entry"
        @click="$router.push(entry.path)"
      >
        <el-icon class="entry-icon"><component :is="entry.icon" /></el-icon>
        <div class="entry-title">{{ entry.title }}</div>
        <div class="entry-desc muted">{{ entry.desc }}</div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useUserStore } from '@/stores/user'

const store = useUserStore()

const MERCHANT_ENTRIES = [
  { path: '/merchant/dashboard', title: '经营看板', icon: 'DataLine', desc: '今日订单、待核销、成交额' },
  { path: '/merchant/sessions', title: '场次排期', icon: 'Calendar', desc: '排期、周模板批量生成' },
  { path: '/merchant/verify', title: '核销台', icon: 'Postcard', desc: '输入核销码完成入场' },
  { path: '/merchant/orders', title: '订单管理', icon: 'Tickets', desc: '本店订单查询与详情' },
  { path: '/merchant/refunds', title: '退款审核', icon: 'RefreshLeft', desc: '审批本店退款申请' },
  { path: '/merchant/activities', title: '体验项目', icon: 'Grid', desc: '项目上下架与编辑' }
]

const ADMIN_ENTRIES = [
  { path: '/admin/dashboard', title: '平台总览', icon: 'DataAnalysis', desc: '订单量与成交额趋势' },
  { path: '/admin/merchants', title: '商家入驻审核', icon: 'Stamp', desc: '审核商家资质' },
  { path: '/admin/refunds', title: '退款仲裁', icon: 'Money', desc: '争议退款平台介入' },
  { path: '/admin/orders', title: '全平台订单', icon: 'List', desc: '跨门店订单查询' },
  { path: '/admin/users', title: '用户管理', icon: 'User', desc: '用户列表与启用停用' },
  { path: '/admin/refund-rules', title: '退改规则', icon: 'SetUp', desc: '阶梯退改配置' },
  { path: '/admin/coupons', title: '优惠券管理', icon: 'Ticket', desc: '发券、停用与领取统计' }
]

const entries = computed(() => {
  if (store.isAdmin) return ADMIN_ENTRIES
  if (store.isMerchant) return MERCHANT_ENTRIES
  return []
})
</script>

<style scoped>
.portal {
  max-width: 1080px;
}

.hello {
  background: #fff;
  border-radius: var(--radius);
  box-shadow: var(--shadow);
  padding: 26px 28px;
  margin-bottom: 18px;
}

.hello h2 {
  margin: 0 0 8px;
  font-size: 22px;
}

.hello p {
  margin: 0;
  font-size: 14px;
}

.entry-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(240px, 1fr));
  gap: 14px;
}

.entry {
  background: #fff;
  border-radius: var(--radius);
  box-shadow: var(--shadow);
  padding: 20px;
  cursor: pointer;
  transition: transform 0.15s, box-shadow 0.15s;
}

.entry:hover {
  transform: translateY(-2px);
  box-shadow: 0 8px 20px rgba(31, 35, 41, 0.1);
}

.entry-icon {
  font-size: 24px;
  color: var(--brand-dark);
  margin-bottom: 10px;
}

.entry-title {
  font-weight: 600;
  margin-bottom: 6px;
}

.entry-desc {
  font-size: 12px;
  line-height: 1.6;
}
</style>
