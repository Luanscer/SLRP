<template>
  <div class="page">
    <div v-loading="loading">
      <!-- 用户信息卡 -->
      <div class="profile-card">
        <el-avatar :size="64" :src="user?.avatar">
          {{ (user?.username || 'U').slice(0, 1) }}
        </el-avatar>
        <div class="p-info">
          <div class="p-name">
            {{ user?.username || '未设置昵称' }}
            <el-tag v-if="member" size="small" type="warning" effect="plain">
              {{ levelName }}
            </el-tag>
          </div>
          <div class="p-phone muted">{{ mask(user?.phone) }}</div>
        </div>
        <div class="p-actions">
          <el-button @click="editVisible = true">编辑资料</el-button>
          <el-button @click="pwdVisible = true">修改密码</el-button>
          <el-button @click="$router.push('/reviews')">我的评价</el-button>
          <el-button @click="$router.push('/merchant/apply')">商家入驻</el-button>
          <el-button type="danger" plain @click="cancelVisible = true">注销账号</el-button>
        </div>
      </div>

      <!-- 会员卡 -->
      <div v-if="member" class="member-card">
        <div class="m-left">
          <div class="m-level">{{ levelName }}</div>
          <div class="m-discount">
            全场体验项目 <b>{{ (Number(member.discount) * 10).toFixed(1) }}</b> 折
          </div>
          <div class="m-stat">
            <span>累计消费 ¥{{ Number(member.totalConsume || 0).toFixed(2) }}</span>
            <span>成交 {{ member.orderCount || 0 }} 单</span>
          </div>
        </div>
        <div class="m-right">
          <el-progress
            type="circle"
            :percentage="growthPercent"
            :width="92"
            color="#ff7a45"
          >
            <template #default>
              <div class="g-num">{{ member.growth || 0 }}</div>
              <div class="g-label">成长值</div>
            </template>
          </el-progress>
          <div class="g-tip" v-if="nextTip">{{ nextTip }}</div>
        </div>
      </div>

      <!-- 我的券包 -->
      <div class="card block">
        <div class="block-head">
          <h2 class="block-title">我的券包</h2>
          <el-link type="primary" :underline="false" @click="couponVisible = true">
            去领券 ›
          </el-link>
        </div>
        <el-tabs v-model="couponTab">
          <el-tab-pane label="未使用" name="0" />
          <el-tab-pane label="已使用" name="1" />
          <el-tab-pane label="已过期" name="2" />
        </el-tabs>
        <div v-if="filteredCoupons.length" class="coupon-grid">
          <div
            v-for="c in filteredCoupons"
            :key="c.userCouponId"
            :class="['ticket', { used: c.status !== 0 }]"
          >
            <div class="t-left">
              <div class="t-rule">{{ c.displayRule }}</div>
              <div class="t-cond" v-if="c.threshold">满 {{ Number(c.threshold) }} 可用</div>
              <div class="t-cond" v-else>无门槛</div>
            </div>
            <div class="t-right">
              <div class="t-title ellipsis">{{ c.title }}</div>
              <div class="t-exp">{{ fmtDate(c.endTime) }} 到期</div>
              <div v-if="c.limitVenueId" class="t-limit">限指定门店</div>
            </div>
          </div>
        </div>
        <el-empty v-else description="这里还没有券" :image-size="70" />
      </div>

      <!-- 我的收藏 -->
      <div class="card block">
        <div class="block-head">
          <h2 class="block-title">我的收藏</h2>
          <span class="muted">{{ favorites.length }} 个</span>
        </div>
        <div v-if="favorites.length" class="fav-list">
          <div
            v-for="f in favorites"
            :key="f.id"
            class="fav-item"
            @click="goActivity(f)"
          >
            <img :src="f.coverImage && f.coverImage.startsWith('http') ? f.coverImage : ph(f)" :alt="f.title" />
            <div class="f-info">
              <div class="ellipsis f-title">{{ f.title }}</div>
              <div class="muted f-sub">{{ f.venueName }}</div>
            </div>
            <span class="price">¥{{ Number(f.price || 0).toFixed(0) }}</span>
          </div>
        </div>
        <el-empty v-else description="还没有收藏的项目" :image-size="70" />
      </div>

      <!-- 浏览足迹 -->
      <div class="card block">
        <div class="block-head">
          <h2 class="block-title">浏览足迹</h2>
          <el-button text size="small" @click="clearBrowse">清空</el-button>
        </div>
        <div v-if="browses.length" class="fav-list">
          <div
            v-for="b in browses"
            :key="b.id"
            class="fav-item"
            @click="$router.push(`/activity/${b.activityId}`)"
          >
            <div class="f-info">
              <div class="ellipsis f-title">{{ b.title || `项目 #${b.activityId}` }}</div>
              <div class="muted f-sub">{{ fmtDate(b.updateTime || b.createTime) }} 浏览</div>
            </div>
            <span v-if="b.price != null" class="price">¥{{ Number(b.price).toFixed(0) }}</span>
          </div>
        </div>
        <el-empty v-else description="暂无浏览记录" :image-size="70" />
      </div>
    </div>

    <!-- 编辑资料 -->
    <el-dialog v-model="editVisible" title="编辑资料" width="420px">
      <el-form label-width="70px">
        <el-form-item label="昵称">
          <el-input v-model="editForm.username" maxlength="20" />
        </el-form-item>
        <el-form-item label="头像">
          <el-input v-model="editForm.avatar" placeholder="图片 URL（演示可留空）" />
        </el-form-item>
        <el-form-item label="真实姓名">
          <el-input v-model="editForm.realName" maxlength="20" />
        </el-form-item>
        <el-form-item label="性别">
          <el-radio-group v-model="editForm.gender">
            <el-radio :value="0">未知</el-radio>
            <el-radio :value="1">男</el-radio>
            <el-radio :value="2">女</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveProfile">保存</el-button>
      </template>
    </el-dialog>

    <!-- 修改密码 -->
    <el-dialog v-model="pwdVisible" title="修改密码" width="400px">
      <el-form label-width="80px">
        <el-form-item label="原密码">
          <el-input v-model="pwdForm.oldPassword" type="password" show-password />
        </el-form-item>
        <el-form-item label="新密码">
          <el-input v-model="pwdForm.newPassword" type="password" show-password
            placeholder="6-20 位字母、数字或符号" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="pwdVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="savePassword">确定</el-button>
      </template>
    </el-dialog>

    <!-- 注销账号 -->
    <el-dialog v-model="cancelVisible" title="注销账号" width="420px">
      <el-alert
        type="warning"
        :closable="false"
        show-icon
        title="注销后账号无法恢复"
        description="个人资料、会员权益、优惠券、收藏与浏览记录将被清除，且所有设备上的登录状态立即失效。历史订单与支付记录会依法留存但不再关联你的个人信息。"
      />
      <el-form label-width="80px" style="margin-top: 16px">
        <el-form-item label="登录密码">
          <el-input v-model="cancelForm.password" type="password" show-password
            placeholder="请输入登录密码以确认注销" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="cancelVisible = false">我再想想</el-button>
        <el-button type="danger" :loading="canceling" @click="doCancelAccount">确认注销</el-button>
      </template>
    </el-dialog>

    <!-- 领券中心 -->
    <el-dialog v-model="couponVisible" title="领券中心" width="520px">
      <div v-if="receivable.length" class="coupon-grid">
        <div v-for="c in receivable" :key="c.id" class="ticket">
          <div class="t-left">
            <div class="t-rule">
              <template v-if="c.type === 1">¥{{ Number(c.value) }}</template>
              <template v-else>{{ (Number(c.value) * 10).toFixed(1) }} 折</template>
            </div>
            <div class="t-cond" v-if="c.threshold">满 {{ Number(c.threshold) }} 可用</div>
            <div class="t-cond" v-else>无门槛</div>
          </div>
          <div class="t-right">
            <div class="t-title ellipsis">{{ c.title }}</div>
            <div class="t-exp">{{ fmtDate(c.endTime) }} 到期</div>
            <el-button size="small" type="primary" @click="receive(c)">领取</el-button>
          </div>
        </div>
      </div>
      <el-empty v-else description="暂无可领取的券" :image-size="70" />
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { userApi, couponApi, favoriteApi, activityApi } from '@/api'
import { useUserStore } from '@/stores/user'

const router = useRouter()
const store = useUserStore()

const loading = ref(false)
const saving = ref(false)
const user = ref(null)
const member = ref(null)
const coupons = ref([])
const couponTab = ref('0')
const favorites = ref([])
const browses = ref([])
const receivable = ref([])

const editVisible = ref(false)
const pwdVisible = ref(false)
const couponVisible = ref(false)
const cancelVisible = ref(false)
const canceling = ref(false)

const editForm = reactive({ username: '', avatar: '', realName: '', gender: 0 })
const pwdForm = reactive({ oldPassword: '', newPassword: '' })
const cancelForm = reactive({ password: '' })

const levelName = computed(() => {
  const names = ['普通会员', '银卡会员', '金卡会员', '黑卡会员']
  return names[member.value?.level || 0] || '普通会员'
})

const growthPercent = computed(() => {
  const g = member.value?.growth || 0
  const lv = member.value?.level || 0
  const ranges = [
    [0, 500],
    [500, 2000],
    [2000, 5000],
    [5000, 10000]
  ]
  const [lo, hi] = ranges[Math.min(lv, 3)]
  return Math.min(100, Math.round(((g - lo) / (hi - lo)) * 100))
})

const nextTip = computed(() => {
  const g = member.value?.growth || 0
  if (g < 500) return `再消费 ¥${500 - g} 升级银卡`
  if (g < 2000) return `再消费 ¥${2000 - g} 升级金卡`
  if (g < 5000) return `再消费 ¥${5000 - g} 升级黑卡`
  return '已是最高等级'
})

const filteredCoupons = computed(() =>
  coupons.value.filter((c) => String(c.status) === couponTab.value)
)

function mask(phone) {
  return phone ? phone.replace(/(\d{3})\d{4}(\d{4})/, '$1****$2') : '—'
}

function fmtDate(v) {
  return (v || '').replace('T', ' ').slice(0, 10)
}

function ph(f) {
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="120" height="80">
    <rect width="120" height="80" fill="#ffe7d6"/>
    <text x="60" y="46" font-size="10" fill="#ff7a45" text-anchor="middle">${(f.title || '').slice(0, 6)}</text>
  </svg>`
  return 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(svg)
}

function goActivity(f) {
  router.push(`/activity/${f.activityId}`)
}

async function loadProfile() {
  const data = await userApi.profile()
  user.value = data.user
  member.value = data.member
  Object.assign(editForm, {
    username: data.user?.username || '',
    avatar: data.user?.avatar || '',
    realName: data.user?.realName || '',
    gender: data.user?.gender ?? 0
  })
}

async function loadCoupons() {
  coupons.value = (await couponApi.mine()) || []
}

async function loadFavorites() {
  // 收藏表只存了 activityId，展示需要标题/封面，所以再按 ID 批量拉一次项目详情
  const res = await favoriteApi.page({ pageNum: 1, pageSize: 8 })
  const rows = res.records || []
  const detailList = await Promise.all(
    rows.map((r) =>
      activityApi.detail(r.activityId).catch(() => null)
    )
  )
  favorites.value = rows.map((r, i) => ({
    id: r.id,
    activityId: r.activityId,
    title: detailList[i]?.title || `项目 #${r.activityId}`,
    venueName: detailList[i]?.venueName,
    coverImage: detailList[i]?.coverImage,
    price: detailList[i]?.price,
    categoryId: detailList[i]?.categoryId
  }))
}

async function loadBrowse() {
  // 足迹表同样只存 activityId，同样需要回查项目补标题与价格
  const rows = (await favoriteApi.recentBrowse(8)) || []
  const detailList = await Promise.all(
    rows.map((r) => activityApi.detail(r.activityId).catch(() => null))
  )
  browses.value = rows.map((r, i) => ({
    ...r,
    title: detailList[i]?.title,
    price: detailList[i]?.price
  }))
}

async function loadReceivable() {
  try {
    receivable.value = (await couponApi.available()) || []
  } catch (e) {
    /* ignore */
  }
}

async function saveProfile() {
  saving.value = true
  try {
    await userApi.updateProfile(editForm)
    ElMessage.success('资料已更新')
    editVisible.value = false
    await loadProfile()
    store.setUser({ username: editForm.username, avatar: editForm.avatar })
  } finally {
    saving.value = false
  }
}

async function savePassword() {
  if (!pwdForm.oldPassword || !pwdForm.newPassword) {
    ElMessage.warning('请填写完整')
    return
  }
  saving.value = true
  try {
    await userApi.changePassword(pwdForm)
    ElMessage.success('密码已修改，请重新登录')
    pwdVisible.value = false
    store.logout()
    router.push('/login')
  } finally {
    saving.value = false
  }
}

async function doCancelAccount() {
  if (!cancelForm.password) {
    ElMessage.warning('请输入登录密码')
    return
  }
  canceling.value = true
  try {
    await userApi.cancelAccount({ password: cancelForm.password })
    ElMessage.success('账号已注销')
    cancelVisible.value = false
    cancelForm.password = ''
    store.logout()
    router.push('/login')
  } finally {
    canceling.value = false
  }
}

async function receive(c) {
  await couponApi.receive(c.id)
  ElMessage.success('领取成功')
  await Promise.all([loadReceivable(), loadCoupons()])
}

async function clearBrowse() {
  await favoriteApi.clearBrowse()
  ElMessage.success('已清空')
  browses.value = []
}

watch(couponVisible, (v) => {
  if (v) loadReceivable()
})

onMounted(async () => {
  loading.value = true
  try {
    await loadProfile()
    await Promise.all([loadCoupons(), loadFavorites(), loadBrowse()])
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.profile-card {
  display: flex;
  align-items: center;
  gap: 18px;
  background: var(--card);
  border-radius: var(--radius);
  box-shadow: var(--shadow);
  padding: 22px 24px;
  margin-bottom: 16px;
}

.p-name {
  font-size: 19px;
  font-weight: 600;
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 6px;
}

.p-phone {
  font-size: 13px;
}

.p-actions {
  margin-left: auto;
}

.member-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 30px;
  background: linear-gradient(120deg, #2b2f36, #3d434d);
  color: #fff;
  border-radius: var(--radius);
  padding: 26px 30px;
  margin-bottom: 16px;
}

.m-level {
  font-size: 21px;
  font-weight: 700;
  margin-bottom: 10px;
  color: #ffd666;
}

.m-discount {
  font-size: 14px;
  opacity: 0.9;
  margin-bottom: 14px;
}

.m-discount b {
  font-size: 22px;
  color: #ffd666;
}

.m-stat {
  display: flex;
  gap: 24px;
  font-size: 13px;
  opacity: 0.75;
}

.m-right {
  text-align: center;
}

.g-num {
  font-size: 20px;
  font-weight: 700;
  color: #1f2329;
}

.g-label {
  font-size: 11px;
  color: #86909c;
}

.g-tip {
  margin-top: 8px;
  font-size: 12px;
  opacity: 0.7;
}

.block {
  margin-bottom: 16px;
}

.block-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 6px;
}

.block-title {
  font-size: 17px;
  margin: 0;
}

.coupon-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 12px;
  margin-top: 8px;
}

.ticket {
  display: flex;
  border: 1px solid #ffd8bf;
  border-radius: 10px;
  overflow: hidden;
  background: #fff9f5;
}

.ticket.used {
  filter: grayscale(1);
  opacity: 0.6;
}

.t-left {
  width: 110px;
  flex-shrink: 0;
  background: linear-gradient(140deg, #ff9f45, #ff7a45);
  color: #fff;
  padding: 14px 8px;
  text-align: center;
  display: flex;
  flex-direction: column;
  justify-content: center;
  gap: 4px;
}

.t-rule {
  font-size: 19px;
  font-weight: 700;
}

.t-cond {
  font-size: 11px;
  opacity: 0.9;
}

.t-right {
  flex: 1;
  padding: 12px 14px;
  display: flex;
  flex-direction: column;
  gap: 6px;
  justify-content: center;
  min-width: 0;
}

.t-title {
  font-size: 13px;
  font-weight: 600;
}

.t-exp {
  font-size: 11px;
  color: var(--ink-3);
}

.t-limit {
  font-size: 11px;
  color: var(--brand);
}

.fav-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
  margin-top: 8px;
}

.fav-item {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 8px;
  border-radius: 8px;
  cursor: pointer;
  transition: background 0.15s;
}

.fav-item:hover {
  background: var(--bg);
}

.fav-item img {
  width: 84px;
  height: 58px;
  border-radius: 6px;
  object-fit: cover;
  flex-shrink: 0;
}

.f-info {
  flex: 1;
  min-width: 0;
}

.f-title {
  font-size: 14px;
  font-weight: 500;
  margin-bottom: 4px;
}

.f-sub {
  font-size: 12px;
}

@media (max-width: 820px) {
  .coupon-grid {
    grid-template-columns: 1fr;
  }
  .member-card {
    flex-direction: column;
    align-items: flex-start;
  }
}
</style>
