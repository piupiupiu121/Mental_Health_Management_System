<script setup lang="ts">
import { ref, onMounted, nextTick } from "vue";
import { useRouter, useRoute } from "vue-router";
import { ElMessage } from "element-plus";
import * as echarts from "echarts";
import { getHistory } from "@/api/assessment";

const router = useRouter();
const route = useRoute();

interface AssessmentRecord {
  id: number;
  scaleType: string;
  createTime: string;
  totalScore: number;
  riskLevel: string;
  interpretation?: string;
  completionTime?: number;
}
const scaleType = ref<string>(String(route.params.scaleType || "PHQ-9"));
const records = ref<AssessmentRecord[]>([]);
const selectedRecord = ref<AssessmentRecord | null>(null);
const loading = ref(false);
let chartLine: echarts.ECharts | null = null;

const SCALE_NAMES: Record<string, string> = {
  "PHQ-9": "PHQ-9 抑郁筛查量表",
  "GAD-7": "GAD-7 焦虑筛查量表",
};

async function fetchHistory() {
  loading.value = true;
  try {
    const res = await getHistory(scaleType.value);
    records.value = res.data.data || [];
    if (records.value.length > 0) {
      selectedRecord.value = records.value[0];
      nextTick(() => initLineChart());
    }
  } catch {
    ElMessage.error("加载历史记录失败");
  } finally {
    loading.value = false;
  }
}

function selectRecord(record: AssessmentRecord) {
  selectedRecord.value = record;
  nextTick(() => initLineChart());
}

function goBack() {
  router.push("/user/assessment");
}

function goResult(record: AssessmentRecord) {
  router.push("/user/assessment/result/" + record.id);
}

function formatDate(dateStr: string) {
  return new Date(dateStr).toLocaleDateString("zh-CN", {
    month: "short", day: "numeric", hour: "2-digit", minute: "2-digit",
    timeZone: "Asia/Shanghai",
  });
}

function initLineChart() {
  const el = document.getElementById("history-line-chart");
  if (!el || !records.value.length) return;
  if (chartLine) chartLine.dispose();
  chartLine = echarts.init(el);

  const dates = records.value.map((r) => formatDate(r.createTime)).reverse();
  const scores = records.value.map((r) => r.totalScore).reverse();

  const option: echarts.EChartsOption = {
    tooltip: { trigger: "axis" },
    xAxis: { type: "category", data: dates, axisLabel: { color: "#8a9aac", fontSize: 11 } },
    yAxis: { type: "value", axisLabel: { color: "#8a9aac" }, splitLine: { lineStyle: { color: "#f0f2f5" } } },
    series: [
      {
        data: scores,
        type: "line",
        smooth: true,
        symbol: "circle",
        symbolSize: 8,
        lineStyle: { color: "#6c9bcf", width: 3 },
        itemStyle: { color: "#6c9bcf" },
        areaStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: "rgba(108, 155, 207, 0.25)" },
            { offset: 1, color: "rgba(108, 155, 207, 0.02)" },
          ]),
        },
      },
    ],
  };
  chartLine.setOption(option);
}

onMounted(() => {
  fetchHistory();
});
</script>

<template>
  <div class="history-page">
    <div class="page-header">
      <el-button round @click="goBack">← 返回</el-button>
      <h1 class="page-title">{{ SCALE_NAMES[scaleType] || scaleType }} 测评历史</h1>
    </div>

    <div v-if="loading" class="loading-card">加载中...</div>

    <div v-else-if="records.length === 0" class="empty-card">
      <p class="empty-text">暂无测评记录</p>
      <el-button class="start-btn" @click="() => router.push('/user/assessment')">去测评</el-button>
    </div>

    <div v-else class="history-content">
      <!-- 折线图 -->
      <div class="chart-card">
        <p class="chart-title">总分变化趋势</p>
        <div id="history-line-chart" class="chart-container" />
      </div>

      <!-- 记录列表 -->
      <div class="record-list">
        <div
          v-for="rec in records"
          :key="rec.id"
          class="record-item"
          :class="{ active: selectedRecord?.id === rec.id }"
          @click="selectRecord(rec)"
        >
          <div class="record-main">
            <span class="record-date">{{ formatDate(rec.createTime) }}</span>
            <span class="record-score">{{ rec.totalScore }} 分</span>
          </div>
          <div class="record-meta">
            <span class="record-risk">{{ rec.riskLevel }}</span>
          </div>
          <el-button size="small" round @click.stop="goResult(rec)">查看详情</el-button>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.history-page {
  max-width: 760px;
  margin: 0 auto;
}

.page-header {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 20px;
}

.page-title {
  font-size: 20px;
  font-weight: 700;
  color: var(--mb-text);
  margin: 0;
}

.loading-card, .empty-card {
  background: rgba(255, 255, 255, 0.92);
  border-radius: var(--mb-radius-lg);
  padding: 60px 28px;
  text-align: center;
}

.empty-text {
  font-size: 14px;
  color: #c0c4cc;
  margin: 0 0 16px;
}

.start-btn {
  height: 40px;
  border-radius: 20px;
  font-size: 14px;
  font-weight: 600;
  color: #fff;
  background: linear-gradient(135deg, #6c9bcf, #7dcea0);
  border: none;
}

/* ===== 折线图 ===== */
.chart-card {
  background: rgba(255, 255, 255, 0.92);
  border-radius: var(--mb-radius-lg);
  padding: 24px 24px 16px;
  box-shadow: 0 2px 12px rgba(108, 155, 207, 0.06);
  margin-bottom: 20px;
}

.chart-title {
  font-size: 15px;
  font-weight: 600;
  color: var(--mb-text);
  margin: 0 0 12px;
}

.chart-container {
  width: 100%;
  height: 240px;
}

/* ===== 记录列表 ===== */
.record-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.record-item {
  background: rgba(255, 255, 255, 0.92);
  border-radius: 12px;
  padding: 16px 20px;
  box-shadow: 0 2px 8px rgba(108, 155, 207, 0.06);
  border: 2px solid transparent;
  cursor: pointer;
  transition: all 0.2s;
  display: flex;
  align-items: center;
  gap: 16px;
}

.record-item:hover,
.record-item.active {
  border-color: #6c9bcf;
}

.record-main {
  flex: 1;
}

.record-date {
  font-size: 14px;
  color: var(--mb-text-muted);
  display: block;
  margin-bottom: 4px;
}

.record-score {
  font-size: 20px;
  font-weight: 700;
  color: #6c9bcf;
}

.record-meta {
  flex-shrink: 0;
}

.record-risk {
  font-size: 12px;
  padding: 3px 10px;
  border-radius: 12px;
  color: var(--mb-text-muted);
  background: #f0f2f5;
}

@media (max-width: 480px) {
  .record-item {
    flex-direction: column;
    align-items: flex-start;
  }
}
</style>
