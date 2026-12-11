<template>
  <div>
    <div class="panel">
      <div class="toolbar">
        <el-tabs v-model="activeTab" style="width: 100%" @tab-change="onTabChange">
          <el-tab-pane label="全部" name="all" />
          <el-tab-pane label="待支付" name="0" />
          <el-tab-pane label="待使用" name="1" />
          <el-tab-pane label="已完成" name="3" />
          <el-tab-pane label="退款中" name="5" />
          <el-tab-pane label="已取消" name="2" />
          <el-tab-pane label="已退款" name="6" />
        </el-tabs>
      </div>
      <div class="toolbar">
        <el-input
          v-model="query.keyword"
          placeholder="订单号 / 项目名"
          clearable
          style="width: 220px"
          @keyup.enter="reload"
          @clear="reload"
        />
        <el-date-picker
          v-model="dateRange"
          type="daterange"
          start-placeholder="开始日期"
          end-placeholder="结束日期"
          value-format="YYYY-MM-DD"
          style="width: 260px"
          @change="reload"
        />
        <el-button type="primary" @click="reload">查询</el-button>
        <el-button @click="reset">重置</el-button>
        <span class="spacer" />
        <span class="muted form-tip">仅显示本店订单，跨门店数据由服务端隔离</span>
      </div>

      <el-table v-loading="loading" :data="rows" empty-text="暂无订单">
        <el-table-column prop="orderNo" label="订单号" width="195">
          <template #default="{ row }">
            <span style="font-family: monospace">{{ row.orderNo }}</span>
          </template>
        </el-table-column>
        <el-table-column label="项目" min-width="170">
          <template #default="{ row }">
            <div class="ellipsis">{{ row.activityTitle }}</div>
            <div class="muted ellipsis" style="font-size: 12px">{{ row.venueName }}</div>
          </template>
        </el-table-column>
        <el-table-column label="场次" width="165">
          <template #default="{ row }">{{ sessionTime(row) }}</template>
        </el-table-column>
        <el-table-column prop="peopleCount" label="人数" width="70" align="center" />
        <el-table-column label="联系人" width="150">
          <template #default="{ row }">
            <div>{{ row.contactName }}</div>
            <div class="muted" style="font-size: 12px">{{ row.contactPhone }}</div>
          </template>
        </el-table-column>
        <el-table-column label="实付" width="105" align="right">
          <template #default="{ row }"><span class="price">¥{{ money(row.payAmount) }}</span></template>
        </el-table-column>
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="orderStatusType(row.status)" size="small">{{ row.statusText }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="下单时间" width="150">
          <template #default="{ row }">{{ dt(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="110" fixed="right">
          <template #default="{ row }">
            <el-button text type="primary" size="small" @click="openDetail(row)">详情</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="table-pager">
        <el-pagination
          v-model:current-page="query.pageNum"
          v-model:page-size="query.pageSize"
          :total="total"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next"
          @current-change="load"
          @size-change="reload"
        />
      </div>
    </div>

    <el-drawer v-model="drawer" title="订单详情" size="520px">
      <template v-if="detail">
        <el-descriptions :column="1" border size="small">
          <el-descriptions-item label="订单号">{{ detail.orderNo }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag :type="orderStatusType(detail.status)" size="small">{{ detail.statusText }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="项目">{{ detail.activityTitle }}</el-descriptions-item>
          <el-descriptions-item label="门店">{{ detail.venueName }}</el-descriptions-item>
          <el-descriptions-item label="场次">{{ sessionTime(detail) }}</el-descriptions-item>
          <el-descriptions-item label="人数">{{ detail.peopleCount }} 人</el-descriptions-item>
          <el-descriptions-item label="联系人">
            {{ detail.contactName }} / {{ detail.contactPhone }}
          </el-descriptions-item>
          <el-descriptions-item label="核销码">
            <span style="font-family: monospace; letter-spacing: 1px">{{ detail.verifyCode }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="单价">¥{{ money(detail.unitPrice) }}</el-descriptions-item>
          <el-descriptions-item label="原价合计">¥{{ money(detail.totalAmount) }}</el-descriptions-item>
          <el-descriptions-item label="优惠">-¥{{ money(detail.discountAmount) }}</el-descriptions-item>
          <el-descriptions-item label="实付">
            <span class="price">¥{{ money(detail.payAmount) }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="下单时间">{{ dt(detail.createTime) }}</el-descriptions-item>
          <el-descriptions-item label="支付时间">{{ dt(detail.payTime) }}</el-descriptions-item>
          <el-descriptions-item label="核销时间">{{ dt(detail.verifyTime) }}</el-descriptions-item>
          <el-descriptions-item label="备注">{{ detail.remark || '—' }}</el-descriptions-item>
        </el-descriptions>

        <template v-if="detail.refundNo">
          <el-divider content-position="left">退款信息</el-divider>
          <el-descriptions :column="1" border size="small">
            <el-descriptions-item label="退款单号">{{ detail.refundNo }}</el-descriptions-item>
            <el-descriptions-item label="退款金额">¥{{ money(detail.refundAmount) }}</el-descriptions-item>
            <el-descriptions-item label="手续费">¥{{ money(detail.refundFee) }}</el-descriptions-item>
            <el-descriptions-item label="退款原因">{{ detail.refundReason || '—' }}</el-descriptions-item>
          </el-descriptions>
        </template>

        <template v-if="detail.rating">
          <el-divider content-position="left">用户评价</el-divider>
          <el-rate :model-value="detail.rating" disabled />
          <p class="muted" style="margin: 8px 0 0">{{ detail.reviewContent || '（无文字内容）' }}</p>
        </template>
      </template>
    </el-drawer>
  </div>
</template>

<script setup>
import { ref, reactive, watch, onMounted } from 'vue'
import { merchantOrderApi } from '@/api'
import { money, dt, sessionTime, orderStatusType } from '@/utils/format'

const loading = ref(false)
const rows = ref([])
const total = ref(0)
const activeTab = ref('all')
const dateRange = ref(null)
const drawer = ref(false)
const detail = ref(null)

const query = reactive({
  pageNum: 1,
  pageSize: 10,
  keyword: '',
  status: undefined,
  dateFrom: undefined,
  dateTo: undefined
})

async function load() {
  loading.value = true
  try {
    const page = await merchantOrderApi.page({ ...query })
    rows.value = (page && page.records) || []
    total.value = (page && page.total) || 0
  } finally {
    loading.value = false
  }
}

function reload() {
  query.pageNum = 1
  load()
}

function onTabChange(name) {
  query.status = name === 'all' ? undefined : Number(name)
  reload()
}

function reset() {
  query.keyword = ''
  query.status = undefined
  dateRange.value = null
  query.dateFrom = undefined
  query.dateTo = undefined
  activeTab.value = 'all'
  reload()
}

async function openDetail(row) {
  detail.value = await merchantOrderApi.detail(row.id)
  drawer.value = true
}

onMounted(load)

// 日期区间变化时同步到查询参数，避免用户还要额外点一次查询
watch(dateRange, (val) => {
  query.dateFrom = val ? val[0] : undefined
  query.dateTo = val ? val[1] : undefined
})
</script>
