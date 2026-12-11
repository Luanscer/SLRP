/** 通用格式化与展示辅助 */

/** 金额格式化：空值显示 0.00，避免表格里出现 "null 元" */
export function money(v) {
  if (v === null || v === undefined || v === '') return '0.00'
  return Number(v).toFixed(2)
}

/** 日期时间：后端 LocalDateTime 序列化为 ISO 字符串，这里换成更易读的形式 */
export function dt(v) {
  if (!v) return '-'
  return String(v).replace('T', ' ').slice(0, 16)
}

export function d(v) {
  if (!v) return '-'
  return String(v).slice(0, 10)
}

/** 场次时间文案：2026-12-11 19:00-21:30 */
export function sessionTime(row) {
  if (!row) return '-'
  const date = row.sessionDate ? String(row.sessionDate).slice(0, 10) : '-'
  const start = row.startTime ? String(row.startTime).slice(0, 5) : ''
  const end = row.endTime ? String(row.endTime).slice(0, 5) : ''
  return `${date} ${start}${end ? '-' + end : ''}`
}

export const ORDER_STATUS = {
  0: { text: '待支付', type: 'warning' },
  1: { text: '待使用', type: 'primary' },
  2: { text: '已取消', type: 'info' },
  3: { text: '已完成', type: 'success' },
  4: { text: '已评价', type: 'success' },
  5: { text: '退款中', type: 'danger' },
  6: { text: '已退款', type: 'info' }
}

export function orderStatusText(status) {
  return ORDER_STATUS[status] ? ORDER_STATUS[status].text : '未知'
}

export function orderStatusType(status) {
  return ORDER_STATUS[status] ? ORDER_STATUS[status].type : 'info'
}

/** 没有真实图床时的渐变占位封面（按文案哈希取色，同一门店每次颜色稳定） */
export function placeholder(seed, w = 400, h = 300) {
  const palette = [
    ['#ffd8bf', '#ffbb96'],
    ['#ffe7ba', '#ffd591'],
    ['#ffd6e7', '#ffadd2'],
    ['#d6e4ff', '#adc6ff'],
    ['#d9f7be', '#b7eb8f'],
    ['#efdbff', '#d3adf7']
  ]
  let hash = 0
  const s = String(seed || 'slrp')
  for (let i = 0; i < s.length; i++) hash = (hash * 31 + s.charCodeAt(i)) % 997
  const c = palette[hash % palette.length]
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="${w}" height="${h}">
    <defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1">
      <stop offset="0%" stop-color="${c[0]}"/><stop offset="100%" stop-color="${c[1]}"/>
    </linearGradient></defs>
    <rect width="100%" height="100%" fill="url(#g)"/>
  </svg>`
  return 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(svg)
}

/** 封面图地址：演示数据里存的是 /images/xxx.jpg 这种本地相对路径，
 *  但项目没有配静态资源服务，直接用会显示裂图。
 *  这里统一「只认 http(s) 外链，其余走渐变占位」，与用户端 ActivityCard 的口径保持一致。
 */
export function coverUrl(url, seed) {
  if (url && /^https?:\/\//i.test(url)) return url
  return placeholder(seed || url || 'slrp')
}

/** 后端存的是逗号分隔字符串，编辑表单需要数组 */export function csvToArr(v) {
  if (!v) return []
  if (Array.isArray(v)) return v
  return String(v)
    .split(',')
    .map((x) => x.trim())
    .filter(Boolean)
}

export function arrToCsv(v) {
  if (!v) return ''
  if (Array.isArray(v)) return v.join(',')
  return String(v)
}

/**
 * 角色文案。
 * 注意：后端角色值不带前缀，就是 USER / MERCHANT / ADMIN
 * （见 CommonConstants.ROLE_MERCHANT = "MERCHANT"，RoleInterceptor 也按此值校验），
 * 前端若写成 ROLE_MERCHANT 会导致角色判断全部失效。
 */
export const ROLE_TEXT = {
  USER: '普通用户',
  MERCHANT: '商家',
  ADMIN: '平台管理员'
}
