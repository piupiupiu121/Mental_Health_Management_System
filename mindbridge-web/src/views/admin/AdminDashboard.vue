<script setup lang="ts">
import { computed, nextTick, onMounted, onUnmounted, ref } from "vue";
import { useRouter } from "vue-router";
import * as echarts from "echarts";
import { ArrowRight, Refresh } from "@element-plus/icons-vue";
import AppPageHeader from "@/components/common/AppPageHeader.vue";
import AppStatCard from "@/components/common/AppStatCard.vue";
import AppButton from "@/components/common/AppButton.vue";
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
    { label: "注册来访者", value: o.totalUsers, unit: "人", hint: `启用 ${o.activeUsers} 人` },
    { label: "疏导师团队", value: o.totalCounselors, unit: "人", hint: `在岗 ${o.activeCounselors} 人` },
    { label: "待处理预警", value: o.pendingAlerts, unit: "条", hint: `高风险未闭环 ${o.highRiskPending} 条` },
    { label: "处理中案例", value: o.processingAlerts, unit: "例", hint: `累计案例 ${o.totalAlerts} 例` },
    { label: "案例结案率", value: `${o.completionRate.toFixed(1)}%`, unit: "", hint: `已结案 ${o.closedAlerts} 例` },
    { label: "综合服务评分", value: o.totalFeedbacks ? o.averageOverallScore.toFixed(1) : "—", unit: o.totalFeedbacks ? "分" : "", hint: `累计反馈 ${o.totalFeedbacks} 份` },
  ];
});

const quickEntries = computed(() => [
  { title: "账号治理", desc: `管理 ${stats.value.overview.totalUsers} 名来访者与 ${stats.value.overview.totalCounselors} 名疏导师`, path: "/admin/users" },
  { title: "疏导师调度", desc: "查看在岗状态、承接量与服务评分", path: "/admin/counselors" },
  { title: "审计追踪", desc: "查询管理员关键操作记录", path: "/admin/logs" },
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
    color: ["#245b52", "#9b8765", "#6f7f78", "#b4a58a"], tooltip: { trigger: "axis" }, legend: { top: 0, right: 0, itemWidth: 10, itemHeight: 10, textStyle: { color: "#60758c" } }, grid: { left: 8, right: 16, top: 42, bottom: 8, containLabel: true },
    xAxis: { type: "category", data: points.map((p) => p.date.slice(5)), axisTick: { show: false }, axisLine: { lineStyle: { color: "#dfe8f0" } }, axisLabel: { color: "#6b7973", interval: points.length > 45 ? 6 : points.length > 20 ? 3 : 0 } },
    yAxis: { type: "value", minInterval: 1, axisLabel: { color: "#6b7973" }, splitLine: { lineStyle: { color: "#e7ebe6" } } },
    series: [ { name: "新增来访者", type: "line", smooth: true, symbolSize: 5, data: points.map((p) => p.newUsers) }, { name: "新增预警", type: "bar", barMaxWidth: 14, data: points.map((p) => p.newAlerts) }, { name: "结案", type: "bar", barMaxWidth: 14, data: points.map((p) => p.closedAlerts) }, { name: "案例反馈", type: "line", smooth: true, symbolSize: 5, data: points.map((p) => p.feedbacks) } ],
  }, true);
}
function resizeChart() { trendChart?.resize(); }
onMounted(() => { loadData(); window.addEventListener("resize", resizeChart); });
onUnmounted(() => { window.removeEventListener("resize", resizeChart); trendChart?.dispose(); trendChart = null; });
</script><template>
  <div v-loading="loading" class="admin-dashboard">
    <AppPageHeader title="管理总览" subtitle="平台账号、预警闭环、服务质量与运营趋势。">
      <template #actions>
        <el-radio-group v-model="days" @change="loadData">
          <el-radio-button :label="7">近 7 天</el-radio-button>
          <el-radio-button :label="30">近 30 天</el-radio-button>
          <el-radio-button :label="90">近 90 天</el-radio-button>
        </el-radio-group>
        <AppButton :loading="loading" @click="loadData">
          <template #prefix><el-icon><Refresh /></el-icon></template>
          刷新
        </AppButton>
      </template>
    </AppPageHeader>

    <div class="meta-row">
      <span>统计区间 {{ stats.range.startDate }} 至 {{ stats.range.endDate }}</span>
      <span>更新于 {{ formatTime(stats.generatedAt) }}</span>
    </div>

    <section class="metric-strip">
      <AppStatCard v-for="card in cards" :key="card.label" :label="card.label" :value="card.value" :unit="card.unit" :hint="card.hint" />
    </section>

    <section class="main-grid">
      <section class="trend-section">
        <header class="section-head">
          <div>
            <h2>平台运营趋势</h2>
            <p>新增用户、风险预警、案例结案与反馈变化</p>
          </div>
          <span class="period-label">{{ stats.range.days }} 天</span>
        </header>
        <div ref="trendRef" class="trend-chart"></div>
      </section>

      <aside class="side-column">
        <nav class="quick-nav" aria-label="管理快捷入口">
          <button v-for="(item, index) in quickEntries" :key="item.title" type="button" class="quick-row" @click="router.push(item.path)">
            <span class="quick-number">{{ String(index + 1).padStart(2, "0") }}</span>
            <span class="quick-copy"><strong>{{ item.title }}</strong><p>{{ item.desc }}</p></span>
            <el-icon><ArrowRight /></el-icon>
          </button>
        </nav>

        <section class="platform-summary">
          <span class="summary-label">平台数据累计</span>
          <div class="summary-row"><strong>{{ stats.overview.totalAssessments }}</strong><span>测评</span></div>
          <div class="summary-row"><strong>{{ stats.overview.totalCheckins }}</strong><span>情绪打卡</span></div>
          <div class="summary-row"><strong>{{ stats.overview.totalAlerts }}</strong><span>预警案例</span></div>
        </section>
      </aside>
    </section>
  </div>
</template>
<style scoped>
.admin-dashboard {
  max-width: 1400px;
  margin: 0 auto;
}

.meta-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 8px 0;
  border-bottom: 1px solid var(--mb-border);
  color: var(--mb-text-muted);
  font-size: 13px;
}

.metric-strip {
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  gap: 20px;
  margin-top: 4px;
}

.main-grid {
  display: grid;
  grid-template-columns: minmax(0, 2fr) minmax(260px, 0.72fr);
  gap: 32px;
  margin-top: 28px;
}

.trend-section {
  min-width: 0;
}

.section-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  padding-bottom: 10px;
  border-bottom: 1px solid var(--mb-border-strong);
}

.section-head h2 {
  margin: 0;
  color: var(--mb-text);
  font-size: 15px;
  font-weight: 620;
}

.section-head p {
  margin: 4px 0 0;
  color: var(--mb-text-muted);
  font-size: 13px;
}

.period-label {
  color: var(--mb-text-muted);
  font-family: "Consolas", monospace;
  font-size: 13px;
}

.trend-chart {
  height: 340px;
}

.side-column {
  min-width: 0;
}

.quick-nav {
  border-top: 1px solid var(--mb-border-strong);
}

.quick-row {
  display: grid;
  grid-template-columns: 28px minmax(0, 1fr) auto;
  gap: 10px;
  align-items: center;
  width: 100%;
  padding: 13px 0;
  border: 0;
  border-bottom: 1px solid var(--mb-border);
  color: var(--mb-text);
  background: transparent;
  text-align: left;
  cursor: pointer;
}

.quick-row:hover {
  color: var(--mb-primary);
}

.quick-number {
  color: var(--mb-text-muted);
  font-family: "Consolas", monospace;
  font-size: 13px;
}

.quick-copy {
  min-width: 0;
}

.quick-copy strong {
  display: block;
  color: inherit;
  font-size: 13px;
  font-weight: 600;
}

.quick-copy p {
  margin: 3px 0 0;
  color: var(--mb-text-muted);
  font-size: 13px;
  line-height: 1.5;
}

.platform-summary {
  margin-top: 28px;
  padding: 12px 0;
  border-top: 1px solid var(--mb-border-strong);
  border-bottom: 1px solid var(--mb-border);
}

.summary-label {
  display: block;
  margin-bottom: 7px;
  color: var(--mb-text-muted);
  font-size: 13px;
  font-weight: 600;
  letter-spacing: 0.65px;
}

.summary-row {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 16px;
  padding: 5px 0;
}

.summary-row strong {
  color: var(--mb-text);
  font-family: "Consolas", monospace;
  font-size: 17px;
  font-weight: 500;
}

.summary-row span {
  color: var(--mb-text-muted);
  font-size: 13px;
}

/* Dashboard interactions */
.quick-row { transition: color 0.16s ease, padding-left 0.16s ease, background-color 0.16s ease; }
.quick-row:hover { padding-left: 4px; background: var(--mb-surface-muted); }
.quick-row .el-icon { transition: transform 0.16s ease; }
.quick-row:hover .el-icon { transform: translateX(3px); }
.trend-section { animation: mb-admin-enter 0.4s ease both; }
.side-column { animation: mb-admin-enter 0.4s 0.08s ease both; }
@keyframes mb-admin-enter { from { opacity: 0; transform: translateY(8px); } to { opacity: 1; transform: translateY(0); } }
@media (max-width: 1200px) {
  .metric-strip {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

@media (max-width: 920px) {
  .main-grid {
    grid-template-columns: 1fr;
    gap: 26px;
  }
}

@media (max-width: 700px) {
  .metric-strip {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 0 18px;
  }

  .meta-row {
    align-items: flex-start;
    flex-direction: column;
    gap: 3px;
  }

  .trend-chart {
    height: 280px;
  }
}
</style>