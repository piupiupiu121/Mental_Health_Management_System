<script setup lang="ts">
import { computed, nextTick, onMounted, onUnmounted, ref } from "vue";
import * as echarts from "echarts";
import {
  AlarmClock,
  CircleCheck,
  DataLine,
  Files,
  Refresh,
  Star,
  Timer,
} from "@element-plus/icons-vue";
import AppStatusBadge from "@/components/common/AppStatusBadge.vue";
import { getWorkStatistics } from "@/api/workStatistics";
import type { WorkStatistics } from "@/api/workStatistics";

const role = localStorage.getItem("role") || "counselor";
const isAdmin = computed(() => role === "admin");
const days = ref(30);
const loading = ref(false);
const stats = ref<WorkStatistics>(createEmptyStats(30));

const trendChartRef = ref<HTMLDivElement>();
const riskChartRef = ref<HTMLDivElement>();
const actionChartRef = ref<HTMLDivElement>();
const feedbackChartRef = ref<HTMLDivElement>();
let trendChart: echarts.ECharts | null = null;
let riskChart: echarts.ECharts | null = null;
let actionChart: echarts.ECharts | null = null;
let feedbackChart: echarts.ECharts | null = null;

const hasRiskData = computed(() => stats.value.riskDistribution.some((item) => item.value > 0));
const hasActionData = computed(() => stats.value.actionDistribution.some((item) => item.value > 0));
const hasFeedbackData = computed(() => stats.value.feedback.count > 0);

const summaryCards = computed(() => {
  const overview = stats.value.overview;
  const period = stats.value.period;
  return [
    {
      label: "累计承接",
      value: overview.totalCases,
      unit: "例",
      hint: `跟进中 ${overview.processingCases} · 已结案 ${overview.closedCases}`,
      icon: Files,
      color: "#2f6b62",
      background: "rgba(47, 107, 98, 0.12)",
    },
    {
      label: "跟进中",
      value: overview.processingCases,
      unit: "例",
      hint: `待回访 ${overview.pendingReturnVisits} · 逾期 ${overview.overdueReturnVisits}`,
      icon: Timer,
      color: "#a9773e",
      background: "rgba(230, 162, 60, 0.12)",
    },
    {
      label: "已结案",
      value: overview.closedCases,
      unit: "例",
      hint: `结案率 ${overview.completionRate.toFixed(1)}%`,
      icon: CircleCheck,
      color: "#4f7f65",
      background: "rgba(79, 127, 101, 0.14)",
    },
    {
      label: "本期工作记录",
      value: period.totalWorkCount,
      unit: "条",
      hint: `跟进 ${period.followUps} · 回访 ${period.returnVisits} · 沟通 ${period.communications}`,
      icon: DataLine,
      color: "#c67a52",
      background: "rgba(198, 122, 82, 0.12)",
    },
    {
      label: "回访待办",
      value: overview.pendingReturnVisits + overview.overdueReturnVisits,
      unit: "项",
      hint: `待回访 ${overview.pendingReturnVisits} · 已逾期 ${overview.overdueReturnVisits}`,
      icon: AlarmClock,
      color: "#b5443e",
      background: "rgba(181, 68, 62, 0.12)",
    },
    {
      label: "综合服务评分",
      value: stats.value.feedback.count > 0 ? stats.value.feedback.averageOverall.toFixed(1) : "—",
      unit: stats.value.feedback.count > 0 ? "分" : "",
      hint: `基于 ${stats.value.feedback.count} 份案例反馈`,
      icon: Star,
      color: "#a9773e",
      background: "rgba(230, 162, 60, 0.12)",
    },
  ];
});

function createEmptyStats(rangeDays: number): WorkStatistics {
  const end = new Date();
  const start = new Date(end);
  start.setDate(end.getDate() - rangeDays + 1);
  const trend = Array.from({ length: rangeDays }, (_, index) => {
    const date = new Date(start);
    date.setDate(start.getDate() + index);
    return {
      date: formatDateValue(date),
      followUps: 0,
      returnVisits: 0,
      escalations: 0,
      closedCases: 0,
      communications: 0,
    };
  });
  return {
    generatedAt: "",
    range: { startDate: formatDateValue(start), endDate: formatDateValue(end), days: rangeDays },
    overview: {
      totalCases: 0,
      processingCases: 0,
      closedCases: 0,
      totalActions: 0,
      totalCommunications: 0,
      pendingReturnVisits: 0,
      overdueReturnVisits: 0,
      completionRate: 0,
      averageHandlingHours: 0,
    },
    period: { followUps: 0, returnVisits: 0, escalations: 0, closedCases: 0, communications: 0, totalWorkCount: 0 },
    trend,
    riskDistribution: [
      { key: "high", name: "高风险", value: 0 },
      { key: "medium", name: "中风险", value: 0 },
      { key: "low", name: "低风险", value: 0 },
    ],
    actionDistribution: [
      { key: "FOLLOW_UP", name: "跟进记录", value: 0 },
      { key: "RETURN_VISIT", name: "完成回访", value: 0 },
      { key: "ESCALATION", name: "转介升级", value: 0 },
      { key: "CLOSE", name: "结案", value: 0 },
    ],
    feedback: {
      count: 0,
      averageOverall: 0,
      averageResponseSpeed: 0,
      averageProfessionalism: 0,
      averageCommunication: 0,
      averageHelpfulness: 0,
    },
    recentActions: [],
  };
}

function formatDateValue(date: Date): string {
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, "0");
  const day = String(date.getDate()).padStart(2, "0");
  return `${year}-${month}-${day}`;
}

function formatDateTime(value?: string): string {
  return value ? value.replace("T", " ").slice(0, 16) : "—";
}

function actionLabel(type: string): string {
  return { FOLLOW_UP: "跟进记录", RETURN_VISIT: "完成回访", ESCALATION: "转介升级", CLOSE: "结案" }[type] || type;
}

function actionTagType(type: string): "primary" | "success" | "warning" | "danger" | "info" {
  return { FOLLOW_UP: "primary", RETURN_VISIT: "success", ESCALATION: "danger", CLOSE: "info" }[type] as
    | "primary"
    | "success"
    | "warning"
    | "danger"
    | "info" || "info";
}

function ensureChart(type: "trend" | "risk" | "action" | "feedback"): echarts.ECharts | null {
  const target = { trend: trendChartRef, risk: riskChartRef, action: actionChartRef, feedback: feedbackChartRef }[type].value;
  if (!target) return null;
  const current = { trend: trendChart, risk: riskChart, action: actionChart, feedback: feedbackChart }[type];
  if (current && !current.isDisposed()) return current;
  const chart = echarts.init(target);
  if (type === "trend") trendChart = chart;
  if (type === "risk") riskChart = chart;
  if (type === "action") actionChart = chart;
  if (type === "feedback") feedbackChart = chart;
  return chart;
}

function renderTrendChart() {
  const chart = ensureChart("trend");
  if (!chart) return;
  const points = stats.value.trend;
  chart.setOption({
    color: ["#2f6b62", "#4f7f65", "#b5443e", "#c67a52", "#a9773e"],
    tooltip: { trigger: "axis" },
    legend: { top: 0, right: 0, itemWidth: 10, itemHeight: 10, textStyle: { color: "#4f5f59" } },
    grid: { left: 12, right: 16, top: 42, bottom: 12, containLabel: true },
    xAxis: {
      type: "category",
      boundaryGap: true,
      data: points.map((item) => item.date.slice(5)),
      axisLabel: { color: "#6b7973", interval: points.length > 45 ? 6 : points.length > 20 ? 3 : 0 },
      axisLine: { lineStyle: { color: "#E4E7ED" } },
      axisTick: { show: false },
    },
    yAxis: {
      type: "value",
      minInterval: 1,
      axisLabel: { color: "#6b7973" },
      splitLine: { lineStyle: { color: "#F0F2F5" } },
    },
    series: [
      { name: "跟进记录", type: "bar", stack: "work", barMaxWidth: 14, data: points.map((item) => item.followUps) },
      { name: "完成回访", type: "bar", stack: "work", barMaxWidth: 14, data: points.map((item) => item.returnVisits) },
      { name: "转介升级", type: "bar", stack: "work", barMaxWidth: 14, data: points.map((item) => item.escalations) },
      { name: "在线沟通", type: "bar", stack: "work", barMaxWidth: 14, data: points.map((item) => item.communications) },
      { name: "结案", type: "line", smooth: true, symbolSize: 6, lineStyle: { width: 2 }, data: points.map((item) => item.closedCases) },
    ],
  }, true);
}

function renderRiskChart() {
  if (!hasRiskData.value) return;
  const chart = ensureChart("risk");
  if (!chart) return;
  const data = stats.value.riskDistribution.filter((item) => item.value > 0);
  chart.setOption({
    color: ["#b5443e", "#a9773e", "#8AB4D4"],
    tooltip: { trigger: "item", formatter: "{b}<br/>{c} 例 ({d}%)" },
    legend: { bottom: 0, itemWidth: 10, itemHeight: 10, textStyle: { color: "#4f5f59" } },
    series: [{
      type: "pie",
      radius: ["48%", "70%"],
      center: ["50%", "44%"],
      avoidLabelOverlap: true,
      itemStyle: { borderColor: "#fff", borderWidth: 3, borderRadius: 5 },
      label: { color: "#4f5f59", formatter: "{b}\n{c} 例" },
      data: data.map((item) => ({ name: item.name, value: item.value })),
    }],
  }, true);
}

function renderActionChart() {
  if (!hasActionData.value) return;
  const chart = ensureChart("action");
  if (!chart) return;
  const items = [...stats.value.actionDistribution].reverse();
  chart.setOption({
    color: ["#4f7f65"],
    tooltip: { trigger: "axis", axisPointer: { type: "shadow" } },
    grid: { left: 12, right: 24, top: 10, bottom: 8, containLabel: true },
    xAxis: { type: "value", minInterval: 1, axisLabel: { color: "#6b7973" }, splitLine: { lineStyle: { color: "#F0F2F5" } } },
    yAxis: { type: "category", data: items.map((item) => item.name), axisLabel: { color: "#4f5f59" }, axisLine: { show: false }, axisTick: { show: false } },
    series: [{
      type: "bar",
      barWidth: 16,
      itemStyle: { borderRadius: [0, 8, 8, 0] },
      label: { show: true, position: "right", color: "#6b7973" },
      data: items.map((item) => item.value),
    }],
  }, true);
}

function renderFeedbackChart() {
  if (!hasFeedbackData.value) return;
  const chart = ensureChart("feedback");
  if (!chart) return;
  const feedback = stats.value.feedback;
  chart.setOption({
    color: ["#2f6b62"],
    tooltip: {},
    radar: {
      center: ["50%", "48%"],
      radius: "64%",
      indicator: [
        { name: "总体", max: 5 },
        { name: "响应", max: 5 },
        { name: "专业", max: 5 },
        { name: "沟通", max: 5 },
        { name: "帮助", max: 5 },
      ],
      axisName: { color: "#4f5f59" },
      splitLine: { lineStyle: { color: "#E8EEF5" } },
      splitArea: { areaStyle: { color: ["#FBFCFE", "#F5F8FC"] } },
      axisLine: { lineStyle: { color: "#E8EEF5" } },
    },
    series: [{
      type: "radar",
      symbolSize: 5,
      lineStyle: { width: 2 },
      areaStyle: { opacity: 0.18 },
      data: [{
        value: [
          feedback.averageOverall,
          feedback.averageResponseSpeed,
          feedback.averageProfessionalism,
          feedback.averageCommunication,
          feedback.averageHelpfulness,
        ],
        name: "平均评分",
      }],
    }],
  }, true);
}

async function renderCharts() {
  await nextTick();
  renderTrendChart();
  renderRiskChart();
  renderActionChart();
  renderFeedbackChart();
}

async function loadData() {
  loading.value = true;
  try {
    const response = await getWorkStatistics(days.value);
    if (response.code === 200 && response.data) {
      stats.value = response.data;
      await renderCharts();
    }
  } finally {
    loading.value = false;
  }
}

function resizeCharts() {
  [trendChart, riskChart, actionChart, feedbackChart].forEach((chart) => chart?.resize());
}

function disposeCharts() {
  [trendChart, riskChart, actionChart, feedbackChart].forEach((chart) => chart?.dispose());
  trendChart = null;
  riskChart = null;
  actionChart = null;
  feedbackChart = null;
}

onMounted(() => {
  loadData();
  window.addEventListener("resize", resizeCharts);
});

onUnmounted(() => {
  window.removeEventListener("resize", resizeCharts);
  disposeCharts();
});
</script>

<template>
  <div v-loading="loading" class="work-stats">
    <header class="page-head">
      <div>
        <div class="title-row">
          <h2>{{ isAdmin ? "工作统计总览" : "个人工作统计" }}</h2>
          <AppStatusBadge :tone="isAdmin ? 'warning' : 'primary'">
            {{ isAdmin ? "平台全量" : "个人数据" }}
          </AppStatusBadge>
        </div>
        <p>{{ isAdmin ? "汇总平台预警承接、人工跟进与服务反馈数据。" : "记录每一次承接、跟进与回访，让工作投入清晰可见。" }}</p>
      </div>
      <div class="page-actions">
        <el-radio-group v-model="days" size="default" @change="loadData">
          <el-radio-button :label="7">近 7 天</el-radio-button>
          <el-radio-button :label="30">近 30 天</el-radio-button>
          <el-radio-button :label="90">近 90 天</el-radio-button>
        </el-radio-group>
        <el-button :icon="Refresh" :loading="loading" @click="loadData">刷新</el-button>
      </div>
    </header>

    <div class="range-tip">
      <span>统计区间：{{ stats.range.startDate }} 至 {{ stats.range.endDate }}</span>
      <span>数据更新：{{ formatDateTime(stats.generatedAt) }}</span>
    </div>

    <section class="stat-grid">
      <el-card v-for="card in summaryCards" :key="card.label" shadow="never" class="stat-card">
        <div class="stat-icon" :style="{ color: card.color, background: card.background }">
          <el-icon :size="22"><component :is="card.icon" /></el-icon>
        </div>
        <div class="stat-content">
          <span class="stat-label">{{ card.label }}</span>
          <strong>{{ card.value }}<small>{{ card.unit }}</small></strong>
          <p>{{ card.hint }}</p>
        </div>
      </el-card>
    </section>

    <section class="chart-grid">
      <el-card shadow="never" class="chart-card trend-card">
        <template #header>
          <div class="card-head">
            <div><strong>工作量趋势</strong><span>按日汇总跟进、回访、沟通与结案</span></div>
            <AppStatusBadge tone="neutral" :dot="false">{{ stats.range.days }} 天</AppStatusBadge>
          </div>
        </template>
        <div ref="trendChartRef" class="chart trend-chart"></div>
      </el-card>

      <el-card shadow="never" class="chart-card">
        <template #header>
          <div class="card-head"><div><strong>风险等级分布</strong><span>当前承接案例构成</span></div></div>
        </template>
        <div class="chart-body">
          <div v-show="hasRiskData" ref="riskChartRef" class="chart"></div>
          <el-empty v-if="!hasRiskData" description="暂无案例数据" :image-size="68" />
        </div>
      </el-card>
    </section>

    <section class="chart-grid lower-grid">
      <el-card shadow="never" class="chart-card">
        <template #header>
          <div class="card-head"><div><strong>工作动作分布</strong><span>累计处理动作类型</span></div></div>
        </template>
        <div class="chart-body">
          <div v-show="hasActionData" ref="actionChartRef" class="chart"></div>
          <el-empty v-if="!hasActionData" description="暂无跟进记录" :image-size="68" />
        </div>
      </el-card>

      <el-card shadow="never" class="chart-card">
        <template #header>
          <div class="card-head">
            <div><strong>案例反馈评分</strong><span>五维平均服务表现</span></div>
            <span class="feedback-count">{{ stats.feedback.count }} 份</span>
          </div>
        </template>
        <div class="chart-body">
          <div v-show="hasFeedbackData" ref="feedbackChartRef" class="chart"></div>
          <el-empty v-if="!hasFeedbackData" description="暂无反馈评分" :image-size="68" />
        </div>
      </el-card>
    </section>

    <el-card shadow="never" class="recent-card">
      <template #header>
        <div class="card-head">
          <div><strong>近期工作记录</strong><span>最近 10 条人工跟进与处置动作</span></div>
          <el-button link type="primary" @click="loadData">更新数据</el-button>
        </div>
      </template>
      <el-table :data="stats.recentActions" stripe>
        <el-table-column label="时间" width="160">
          <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="来访者编号" width="120">
          <template #default="{ row }"><span class="user-code">{{ row.userCode || "—" }}</span></template>
        </el-table-column>
        <el-table-column label="动作" width="110">
          <template #default="{ row }"><AppStatusBadge :tone="actionTagType(row.actionType)">{{ actionLabel(row.actionType) }}</AppStatusBadge></template>
        </el-table-column>
        <el-table-column prop="content" label="处理内容" min-width="360" show-overflow-tooltip>
          <template #default="{ row }">{{ row.content || "—" }}</template>
        </el-table-column>
        <template #empty><el-empty description="暂无工作记录" :image-size="72" /></template>
      </el-table>
    </el-card>
  </div>
</template>
<style scoped>
.work-stats {
  max-width: 1440px;
  min-height: 100%;
  margin: 0 auto;
  color: #1f2d2a;
}

.page-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 18px;
  margin-bottom: 14px;
}

.title-row {
  display: flex;
  align-items: center;
  gap: 10px;
}

.title-row h2 {
  margin: 0;
  font-size: 22px;
  line-height: 1.3;
}

.page-head p {
  margin: 7px 0 0;
  color: #6b7973;
  font-size: 14px;
}

.page-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  justify-content: flex-end;
}

.range-tip {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  padding: 10px 14px;
  margin-bottom: 14px;
  border: 1px solid rgba(47, 107, 98, 0.12);
  border-radius: 10px;
  background: rgba(47, 107, 98, 0.055);
  color: #7b8794;
  font-size: 13px;
}

.stat-grid {
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  gap: 14px;
  margin-bottom: 16px;
}

.stat-card {
  border: 1px solid #e7ebe6;
  border-radius: 15px;
  box-shadow: 0 3px 14px rgba(32, 72, 110, 0.04);
  transition: transform 0.22s ease, box-shadow 0.22s ease;
}

.stat-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 8px 22px rgba(32, 72, 110, 0.08);
}

.stat-card :deep(.el-card__body) {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding: 17px 15px;
}

.stat-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 auto;
  width: 42px;
  height: 42px;
  border-radius: 12px;
}

.stat-content {
  min-width: 0;
}

.stat-label {
  display: block;
  color: #7b8794;
  font-size: 14px;
}

.stat-content strong {
  display: block;
  margin-top: 3px;
  color: #2f3b4c;
  font-size: 25px;
  line-height: 1.15;
  font-variant-numeric: tabular-nums;
}

.stat-content strong small {
  margin-left: 3px;
  color: #6b7973;
  font-size: 13px;
  font-weight: 400;
}

.stat-content p {
  margin: 7px 0 0;
  overflow: hidden;
  color: #a0a8b3;
  font-size: 13px;
  line-height: 1.4;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.chart-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.75fr) minmax(310px, 0.85fr);
  gap: 16px;
  margin-bottom: 16px;
}

.lower-grid {
  grid-template-columns: repeat(2, minmax(0, 1fr));
}

.chart-card,
.recent-card {
  border: 1px solid #e7ebe6;
  border-radius: 15px;
  box-shadow: 0 3px 14px rgba(32, 72, 110, 0.04);
}

.chart-card :deep(.el-card__header),
.recent-card :deep(.el-card__header) {
  padding: 16px 18px 13px;
  border-bottom-color: #e7ebe6;
}

.chart-card :deep(.el-card__body) {
  padding: 12px 16px 16px;
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.card-head strong {
  display: block;
  color: #3a4656;
  font-size: 15px;
}

.card-head span {
  display: block;
  margin-top: 4px;
  color: #a0a8b3;
  font-size: 13px;
}

.feedback-count {
  margin-top: 0 !important;
  color: #2f6b62 !important;
  font-variant-numeric: tabular-nums;
}

.chart-body {
  display: flex;
  align-items: center;
  justify-content: center;
  height: 286px;
}

.chart {
  width: 100%;
  height: 286px;
}

.trend-chart {
  height: 326px;
}

.trend-card :deep(.el-card__body) {
  padding-bottom: 8px;
}

.recent-card {
  margin-bottom: 4px;
}

.recent-card :deep(.el-card__body) {
  padding: 6px 16px 16px;
}

.recent-card :deep(.el-table th.el-table__cell) {
  background: #f7f4ed;
  color: #66758a;
}

.user-code {
  color: #2f6b62;
  font-family: "Consolas", monospace;
  font-weight: 600;
}

@media (max-width: 1280px) {
  .stat-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

@media (max-width: 980px) {
  .chart-grid,
  .lower-grid {
    grid-template-columns: minmax(0, 1fr);
  }

  .page-head {
    align-items: flex-start;
    flex-direction: column;
  }

  .page-actions {
    justify-content: flex-start;
  }
}

@media (max-width: 700px) {
  .stat-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 10px;
  }

  .stat-card :deep(.el-card__body) {
    padding: 14px 12px;
  }

  .stat-content strong {
    font-size: 21px;
  }

  .range-tip {
    flex-direction: column;
    gap: 5px;
  }

  .chart,
  .chart-body {
    height: 250px;
  }

  .trend-chart {
    height: 290px;
  }
}
</style>