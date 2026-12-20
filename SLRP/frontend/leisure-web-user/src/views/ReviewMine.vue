<template>
  <div class="page">
    <div class="head">
      <h1>我的评价</h1>
      <p class="muted">共 {{ list.length }} 条评价</p>
    </div>

    <div v-loading="loading" class="list-wrap">
      <template v-if="list.length">
        <div v-for="r in list" :key="r.id" class="review-card">
          <div class="r-head">
            <div class="r-activity">
              <router-link :to="`/activity/${r.activityId}`" class="r-title ellipsis">
                {{ r.activityTitle || `项目 #${r.activityId}` }}
              </router-link>
              <span class="muted r-meta">
                {{ r.sessionDate }} 参加{{ r.peopleCount ? ` · ${r.peopleCount} 人` : '' }}
              </span>
            </div>
            <div class="r-tags">
              <el-tag v-if="r.anonymous" size="small" type="info" effect="plain">匿名</el-tag>
              <el-tag v-if="r.status === 0" size="small" type="danger" effect="plain">已被平台隐藏</el-tag>
            </div>
          </div>

          <div class="r-rate">
            <el-rate :model-value="r.rating" disabled size="small" />
            <span class="muted r-time">{{ fmt(r.createTime) }}</span>
          </div>

          <p class="r-content">{{ r.content }}</p>

          <div v-if="imagesOf(r).length" class="r-images">
            <el-image
              v-for="(img, i) in imagesOf(r)"
              :key="i"
              :src="img"
              :preview-src-list="imagesOf(r)"
              :initial-index="i"
              fit="cover"
              class="r-image"
              preview-teleported
            />
          </div>

          <div v-if="r.followUp" class="r-follow">
            <div class="r-follow-head">
              <span class="r-follow-label">追加评价</span>
              <span class="muted r-time">{{ fmt(r.followUpTime) }}</span>
            </div>
            <p class="r-content">{{ r.followUp }}</p>
            <div v-if="imagesOf(r, r.followUpImages).length" class="r-images">
              <el-image
                v-for="(img, i) in imagesOf(r, r.followUpImages)"
                :key="i"
                :src="img"
                :preview-src-list="imagesOf(r, r.followUpImages)"
                :initial-index="i"
                fit="cover"
                class="r-image"
                preview-teleported
              />
            </div>
          </div>

          <div v-if="r.editCount > 0" class="r-edited muted">
            已修改 {{ r.editCount }} 次
            <span v-if="r.lastEditTime">· 最近 {{ fmt(r.lastEditTime) }}</span>
          </div>

          <div v-if="r.reply" class="r-reply">
            <span class="r-reply-label">商家回复：</span>{{ r.reply }}
            <span v-if="r.replyTime" class="muted r-reply-time">{{ fmt(r.replyTime) }}</span>
          </div>

          <div class="r-foot">
            <el-button v-if="r.editable" size="small" @click="openEdit(r)">修改评价</el-button>
            <el-button v-if="r.canFollowUp" size="small" @click="openFollowUp(r)">追加评价</el-button>
            <el-button size="small" text @click="$router.push(`/order/${r.orderId}`)">
              查看订单 →
            </el-button>
          </div>
        </div>
      </template>
      <el-empty v-else-if="!loading" description="还没有写过评价，去体验一次吧">
        <el-button type="primary" @click="$router.push('/activities')">去逛体验项目</el-button>
      </el-empty>
    </div>

    <!-- 修改评价 -->
    <el-dialog v-model="editVisible" title="修改评价" width="520px" destroy-on-close>
      <div class="dlg-body">
        <div class="dlg-row">
          <span class="dlg-label">评分</span>
          <el-rate v-model="editForm.rating" />
        </div>
        <el-input
          v-model="editForm.content"
          type="textarea"
          :rows="5"
          maxlength="1000"
          show-word-limit
          placeholder="说说你的体验，帮助其他人参考"
        />
        <el-input v-model="editForm.images" placeholder="图片地址，多个用逗号分隔（可选）" />
        <el-checkbox v-model="editForm.anonymous">匿名评价</el-checkbox>
        <p class="muted dlg-tip">
          评价可以在发布后 30 天内修改，最多修改 3 次。修改后本人信息与评分会同步重新计算。
        </p>
      </div>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitEdit">保存修改</el-button>
      </template>
    </el-dialog>

    <!-- 追评 -->
    <el-dialog v-model="followVisible" title="追加评价" width="520px" destroy-on-close>
      <div class="dlg-body">
        <p class="muted">补充一下实际体验，帮到更多想尝试的人。每条评价只能追加一次。</p>
        <el-input
          v-model="followForm.content"
          type="textarea"
          :rows="5"
          maxlength="1000"
          show-word-limit
          placeholder="补充你的真实体验"
        />
        <el-input v-model="followForm.images" placeholder="图片地址，多个用逗号分隔（可选）" />
      </div>
      <template #footer>
        <el-button @click="followVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitFollow">发布追评</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { orderApi } from '@/api'

const loading = ref(false)
const list = ref([])
const saving = ref(false)
const editVisible = ref(false)
const followVisible = ref(false)
const editForm = reactive({ id: null, rating: 5, content: '', images: '', anonymous: false })
const followForm = reactive({ id: null, content: '', images: '' })

function openEdit(r) {
  editForm.id = r.id
  editForm.rating = r.rating
  editForm.content = r.content || ''
  editForm.images = r.images || ''
  editForm.anonymous = !!r.anonymous
  editVisible.value = true
}

function openFollowUp(r) {
  followForm.id = r.id
  followForm.content = ''
  followForm.images = ''
  followVisible.value = true
}

async function submitEdit() {
  if (!editForm.rating) {
    ElMessage.warning('请选择评分')
    return
  }
  if (!editForm.content || !editForm.content.trim()) {
    ElMessage.warning('请填写评价内容')
    return
  }
  saving.value = true
  try {
    await orderApi.updateReview(editForm.id, {
      rating: editForm.rating,
      content: editForm.content.trim(),
      images: editForm.images.trim(),
      anonymous: editForm.anonymous
    })
    ElMessage.success('评价已修改')
    editVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function submitFollow() {
  if (!followForm.content || !followForm.content.trim()) {
    ElMessage.warning('请填写追评内容')
    return
  }
  saving.value = true
  try {
    await orderApi.followUpReview(followForm.id, {
      content: followForm.content.trim(),
      images: followForm.images.trim()
    })
    ElMessage.success('已发布追评')
    followVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

function fmt(t) {
  return t ? String(t).replace('T', ' ').slice(0, 16) : ''
}

/** 晒图字段按逗号拆分为 URL 数组，空串或 null 返回空数组 */
function imagesOf(r, field = 'images') {
  return (r[field] || '')
    .split(',')
    .map((s) => s.trim())
    .filter(Boolean)
}

async function load() {
  loading.value = true
  try {
    const rows = await orderApi.myReviews()
    list.value = Array.isArray(rows) ? rows : rows?.records || []
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.head {
  display: flex;
  align-items: baseline;
  gap: 12px;
  margin-bottom: 14px;
}

.head h1 {
  font-size: 24px;
  margin: 0;
}

.list-wrap {
  min-height: 240px;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.review-card {
  background: var(--card);
  border-radius: var(--radius);
  box-shadow: var(--shadow);
  padding: 18px 20px;
}

.r-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 8px;
}

.r-activity {
  min-width: 0;
  display: flex;
  align-items: baseline;
  gap: 10px;
  flex-wrap: wrap;
}

.r-title {
  font-size: 15px;
  font-weight: 600;
  color: var(--ink);
  max-width: 420px;
}

.r-title:hover {
  color: var(--brand);
}

.r-meta {
  font-size: 12px;
}

.r-tags {
  display: flex;
  gap: 6px;
  flex-shrink: 0;
}

.r-rate {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 8px;
}

.r-time {
  margin-left: auto;
  font-size: 12px;
}

.r-content {
  margin: 0;
  font-size: 14px;
  line-height: 1.7;
  color: var(--ink-2);
  white-space: pre-wrap;
  word-break: break-word;
}

.r-images {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  margin-top: 10px;
}

.r-image {
  width: 84px;
  height: 84px;
  border-radius: 8px;
  cursor: pointer;
}

.r-reply {
  margin-top: 12px;
  padding: 10px 12px;
  background: var(--bg);
  border-radius: 8px;
  font-size: 13px;
  line-height: 1.6;
  color: var(--ink-2);
}

.r-reply-label {
  font-weight: 600;
  color: var(--ink);
}

.r-reply-time {
  margin-left: 8px;
  font-size: 12px;
}

.r-foot {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  margin-top: 8px;
}

.r-follow {
  margin-top: 10px;
  padding: 10px 12px;
  background: var(--bg);
  border-radius: 8px;
}

.r-follow-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 4px;
}

.r-follow-label {
  font-size: 12px;
  font-weight: 600;
  color: var(--brand);
}

.r-edited {
  margin-top: 6px;
  font-size: 12px;
}

.dlg-body {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.dlg-row {
  display: flex;
  align-items: center;
  gap: 10px;
}

.dlg-label {
  font-size: 13px;
  color: var(--ink-2);
  min-width: 36px;
}

.dlg-tip {
  margin: 0;
  font-size: 12px;
  line-height: 1.6;
}
</style>
