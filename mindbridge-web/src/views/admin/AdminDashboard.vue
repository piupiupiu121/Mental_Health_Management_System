<script setup lang="ts">
import { computed, nextTick, onMounted, onUnmounted, ref } from "vue";
import { useRouter } from "vue-router";
import * as echarts from "echarts";
import { ArrowRight, CircleCheck, Clock, DataAnalysis, Refresh, User, UserFilled, Warning } from "@element-plus/icons-vue";
import AppPageHeader from "@/components/common/AppPageHeader.vue";
import AppStatCard from "@/components/common/AppStatCard.vue";
import { getAdminDashboard } from "@/api/admin";
import type { AdminDashboard } from "@/api/admin";

const router = useRouter();
const days = ref(30);
const loading = ref(false);
const stats = ref<AdminDashboard>(createEmpty(30));
const trendRef = ref<HTMLDivElement>();
let trendChart: echarts.ECharts | null = null;

const cards = computed(() => {
  const o = stats.value.overview;
  return [
    { label: "注册来访者", value: o.totalUsers, unit: "人", hint: `启用 ${o.activeUsers} 人`, icon: User, color: "#4f89c4", bg: "#edf5fd" },
    { label: "疏导师团队", value: o.totalCounselors, unit: "人", hint: `在岗 ${o.activeCounselors} 人`, icon: UserFilled, color: "#48a89f", bg: "#edf9f7" },
    { label: "待处理预警", value: o.pendingAlerts, unit: "条", hint: `高风险未闭环 ${o.highRiskPending} 条`, icon: Warning, color: "#e18b42", bg: "#fff5e9" },
    { label: "处理中案例", value: o.processingAlerts, unit: "例", hint: `累计案例 ${o.totalAlerts} 例`, icon: Clock, color: "#8a6bc0", bg: "#f4f0fc" },
    { label: "案例结案率", value: `${o.completionRate.toFixed(1)}%`, unit: "", hint: `已结案 ${o.closedAlerts} 例`, icon: CircleCheck, color: "#53a66f", bg: "#eef9f1" },
    { label: "综合服务评分", value: o.totalFeedbacks ? o.averageOverallScore.toFixed(1) : "—", unit: o.totalFeedbacks ? "分" : "", hint: `累计反馈 ${o.totalFeedbacks} 份`, icon: DataAnalysis, color: "#cf8a34", bg: "#fff7e8" },
  ];
});

const quickEntries = computed(() => [
  { title: "账号治理", desc: `管理 ${stats.value.overview.totalUsers} 名来访者与 ${stats.value.overview.totalCounselors} 名疏导师`, path: "/admin/users", color: "#4f89c4" },
  { title: "疏导师调度", desc: "查看在岗状态、承接量与服务评分", path: "/admin/counselors", color: "#48a89f" },
  { title: "审计追踪", desc: "查询管理员关键操作记录", path: "/admin/logs", color: "#8a6bc0" },
]);

function dateValue(date: Date) { return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, "0")}-${String(date.getDate()).padStart(2, "0")}`; }
function createEmpty(rangeDays: number): AdminDashboard {
  const end = new Date();
  const start = new Date(end);
  start.setDate(end.getDate() - rangeDays + 1);
  const trend = Array.from({ length: rangeDays }, (_, index) => {
    const date = new Date(start);
    date.setDate(start.getDate() + index);
    return { date: dateValue(date), newUsers: 0, newAlerts: 0, closedAlerts: 0, feedbacks: 0 };
  });
  return { generatedAt: "", range: { startDate: dateValue(start), endDate: dateValue(end), days: rangeDays }, overview: { totalUsers: 0, activeUsers: 0, totalCounselors: 0, activeCounselors: 0, totalAlerts: 0, pendingAlerts: 0, processingAlerts: 0, closedAlerts: 0, highRiskPending: 0, totalAssessments: 0, totalCheckins: 0, totalFeedbacks: 0, averageOverallScore: 0, completionRate: 0 }, trend };
}
function formatTime(value?: string) { return value ? value.replace("T", " ").slice(0, 16) : "—"; }

async function loadData() {
  loading.value = true;
  try {
    const res = await getAdminDashboard(days.value);
    if (res.code === 200 && res.data) { stats.value = res.data; await nextTick(); renderTrend(); }
  } finally { loading.value = false; }
}

function renderTrend() {
  if (!trendRef.value) return;
  if (!trendChart || trendChart.isDisposed()) trendChart = echarts.init(trendRef.value);
  const points = stats.value.trend;
  trendChart.setOption({
    color: ["#4f89c4", "#e18b42", "#53a66f", "#8a6bc0"], tooltip: { trigger: "axis" }, legend: { top: 0, right: 0, itemWidth: 10, itemHeight: 10, textStyle: { color: "#60758c" } }, grid: { left: 8, right: 16, top: 42, bottom: 8, containLabel: true },
    xAxis: { type: "category", data: points.map((p) => p.date.slice(5)), axisTick: { show: false }, axisLine: { lineStyle: { color: "#dfe8f0" } }, axisLabel: { color: "#8494a6", interval: points.length > 45 ? 6 : points.length > 20 ? 3 : 0 } },
    yAxis: { type: "value", minInterval: 1, axisLabel: { color: "#8494a6" }, splitLine: { lineStyle: { color: "#edf2f6" } } },
    series: [ { name: "新增来访者", type: "line", smooth: true, symbolSize: 5, data: points.map((p) => p.newUsers) }, { name: "新增预警", type: "bar", barMaxWidth: 14, data: points.map((p) => p.newAlerts) }, { name: "结案", type: "bar", barMaxWidth: 14, data: points.map((p) => p.closedAlerts) }, { name: "案例反馈", type: "line", smooth: true, symbolSize: 5, data: points.map((p) => p.feedbacks) } ],
  }, true);
}
function resizeChart() { trendChart?.resize(); }
onMounted(() => { loadData(); window.addEventListener("resize", resizeChart); });
onUnmounted(() => { window.removeEventListener("resize", resizeChart); trendChart?.dispose(); trendChart = null; });
</script><template>
  <div v-loading="loading" class="admin-dashboard">
    <AppPageHeader title="管理总览" subtitle="平台账号、预警闭环、服务质量与运营趋势。"><template #actions><el-radio-group v-model="days" @change="loadData"><el-radio-button :label="7">近 7 天</el-radio-button><el-radio-button :label="30">近 30 天</el-radio-button><el-radio-button :label="90">近 90 天</el-radio-button></el-radio-group><el-button :icon="Refresh" :loading="loading" @click="loadData">刷新</el-button></template></AppPageHeader>
    <div class="range-line"><span>统计区间 {{ stats.range.startDate }} 至 {{ stats.range.endDate }}</span><span>更新于 {{ formatTime(stats.generatedAt) }}</span></div>
    <section class="stat-grid"><AppStatCard v-for="card in cards" :key="card.label" :label="card.label" :value="card.value" :unit="card.unit" :hint="card.hint" :icon="card.icon" :color="card.color" /></section>
    <section class="main-grid">
      <el-card shadow="never" class="trend-card"><template #header><div class="card-head"><div><strong>平台运营趋势</strong><span>新增用户、风险预警、案例结案与反馈变化</span></div><el-tag type="info" effect="plain">{{ stats.range.days }} 天</el-tag></div></template><div ref="trendRef" class="trend-chart"></div></el-card>
      <div class="quick-column"><el-card v-for="item in quickEntries" :key="item.title" shadow="never" class="quick-card" @click="router.push(item.path)"><div class="quick-dot" :style="{ background: item.color }" /><div><strong>{{ item.title }}</strong><p>{{ item.desc }}</p></div><el-icon :color="item.color"><ArrowRight /></el-icon></el-card><el-card shadow="never" class="platform-card"><span>平台数据累计</span><div><strong>{{ stats.overview.totalAssessments }}</strong><small>测评</small></div><div><strong>{{ stats.overview.totalCheckins }}</strong><small>情绪打卡</small></div><div><strong>{{ stats.overview.totalAlerts }}</strong><small>预警案例</small></div></el-card></div>
    </section>
  </div>
</template>
<style scoped>
.admin-dashboard{max-width:1440px;margin:0 auto}.page-head{display:flex;align-items:flex-end;justify-content:space-between;gap:16px;margin-bottom:14px}.page-head h2{margin:0;color:#243b53;font-size:22px}.page-head p{margin:7px 0 0;color:#8494a6;font-size:13px}.actions{display:flex;gap:10px;flex-wrap:wrap}.range-line{display:flex;justify-content:space-between;padding:9px 13px;margin-bottom:15px;border:1px solid #e5edf4;border-radius:9px;background:#f8fbfd;color:#8393a5;font-size:12px}.stat-grid{display:grid;grid-template-columns:repeat(6,minmax(0,1fr));gap:13px;margin-bottom:16px}.stat-card{border:1px solid #e8eff5;border-radius:14px;box-shadow:0 4px 16px rgba(41,73,104,.045);transition:transform .2s,box-shadow .2s}.stat-card:hover{transform:translateY(-2px);box-shadow:0 8px 22px rgba(41,73,104,.08)}.stat-card :deep(.el-card__body){display:flex;gap:11px;padding:16px 14px}.stat-icon{width:42px;height:42px;border-radius:11px;display:flex;align-items:center;justify-content:center;flex-shrink:0}.stat-card span{display:block;color:#7d8d9f;font-size:12px}.stat-card strong{display:block;margin-top:2px;color:#263c52;font-size:24px;font-variant-numeric:tabular-nums}.stat-card strong small{margin-left:3px;color:#93a0af;font-size:11px;font-weight:400}.stat-card p{margin:5px 0 0;color:#a0adba;font-size:11px;white-space:nowrap}.main-grid{display:grid;grid-template-columns:minmax(0,2fr) minmax(280px,.82fr);gap:16px}.trend-card,.quick-card,.platform-card{border:1px solid #e8eff5;border-radius:14px;box-shadow:0 4px 16px rgba(41,73,104,.045)}.trend-card :deep(.el-card__header){padding:16px 18px 12px;border-bottom-color:#edf2f6}.trend-card :deep(.el-card__body){padding:8px 16px 12px}.card-head{display:flex;justify-content:space-between;align-items:center}.card-head strong{display:block;color:#334b63;font-size:15px}.card-head span{display:block;margin-top:4px;color:#98a6b4;font-size:12px}.trend-chart{height:360px}.quick-column{display:flex;flex-direction:column;gap:12px}.quick-card{cursor:pointer}.quick-card :deep(.el-card__body){display:flex;align-items:center;gap:11px;padding:17px}.quick-dot{width:9px;height:34px;border-radius:6px;flex-shrink:0}.quick-card div:nth-child(2){flex:1}.quick-card strong{color:#334b63;font-size:14px}.quick-card p{margin:5px 0 0;color:#95a3b1;font-size:12px}.platform-card{background:linear-gradient(145deg,#1d3853,#244b62);border:0}.platform-card :deep(.el-card__body){display:grid;grid-template-columns:repeat(3,1fr);gap:8px;padding:18px}.platform-card>span{grid-column:1/4;color:#9eb6c9;font-size:12px}.platform-card div{text-align:center}.platform-card strong{display:block;color:#fff;font-size:22px}.platform-card small{color:#89a8bd;font-size:11px}@media(max-width:1280px){.stat-grid{grid-template-columns:repeat(3,1fr)}}@media(max-width:980px){.main-grid{grid-template-columns:1fr}.page-head{flex-direction:column;align-items:flex-start}}@media(max-width:700px){.stat-grid{grid-template-columns:repeat(2,1fr)}.range-line{flex-direction:column;gap:4px}.trend-chart{height:290px}}
</style>