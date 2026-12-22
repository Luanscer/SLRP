<template>
  <footer class="footer">
    <div class="footer-inner">
      <div class="about">
        <div class="brand">闲时预约</div>
        <p class="desc">
          线下休闲体验预约平台 —— 剧本杀、密室逃脱、桌游、手作陶艺、烘焙、射箭，
          按场次预约、到场核销、阶梯退改。
        </p>
      </div>
      <div class="cols">
        <div class="col">
          <div class="col-title">发现</div>
          <router-link to="/activities">全部项目</router-link>
          <router-link to="/venues">附近门店</router-link>
        </div>
        <div class="col">
          <div class="col-title">我的</div>
          <router-link to="/orders">我的订单</router-link>
          <router-link to="/mine">个人中心</router-link>
          <router-link to="/merchant/apply">商家入驻</router-link>
        </div>
        <div class="col">
          <div class="col-title">关于</div>
          <span class="static">毕业设计作品</span>
          <span class="static">Spring Cloud 微服务</span>
        </div>
      </div>
    </div>
    <div class="copyright">
      © 2026 闲时预约 · 基于 Spring Cloud 的线下休闲体验预约平台
    </div>
  </footer>
</template>

<style scoped>
.footer {
  background: #1f2329;
  color: #c9cdd4;
  padding: 40px 16px 20px;
}

.footer-inner {
  max-width: 1180px;
  margin: 0 auto;
  display: flex;
  justify-content: space-between;
  gap: 40px;
  flex-wrap: wrap;
}

.brand {
  font-size: 18px;
  font-weight: 700;
  color: #fff;
  margin-bottom: 10px;
}

.desc {
  max-width: 420px;
  font-size: 13px;
  line-height: 1.8;
  color: #86909c;
  margin: 0;
}

.cols {
  display: flex;
  gap: 64px;
}

.col {
  display: flex;
  flex-direction: column;
  gap: 10px;
  font-size: 13px;
}

.col-title {
  color: #fff;
  font-weight: 600;
  margin-bottom: 4px;
}

.col a:hover {
  color: var(--brand);
}

.static {
  color: #86909c;
}

.copyright {
  max-width: 1180px;
  margin: 28px auto 0;
  padding-top: 16px;
  border-top: 1px solid #2e333b;
  font-size: 12px;
  color: #6b7280;
}
</style>
