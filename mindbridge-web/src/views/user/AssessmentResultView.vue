<script setup lang="ts">
import { ref, onMounted, computed, nextTick } from "vue";
import { useRouter, useRoute } from "vue-router";
import { ElMessage } from "element-plus";
import * as echarts from "echarts";
import request from "@/api/index";

const router = useRouter();
const route = useRoute();

const recordId = ref<number>(Number(route.params.id));
const record = ref<any>(null);
const loading = ref(false);
let chartRef: echarts.ECharts | null = null;

const SCALE_NAMES: Record<string, string> = {
  "PHQ-9": "PHQ-9 抑郁筛查量表",
  "GAD-7": "GAD-7 焦虑筛查量表",
};

const RISK_META: Record<string, { label: string; color: string; bgColor: string }> = {
  normal:            { label: "无异常", color: "#7DCEA0", bgColor: "rgba(125, 206, 160, 0.12)" },
  mild:              { label: "轻度",   color: "#FFD93D", bgColor: "rgba(255, 217, 61, 0.12)" },
  moderate:          { label: "中度",   color: "#E6A23C", bgColor: "rgba(230, 162, 60, 0.12)" },
  "moderately-severe": { label: "中重度", color: "#F56C6C", bgColor: "rgba(245, 108, 108, 0.12)" },
  severe:            { label: "重度",   color: "#e74c3c", bgColor: "rgba(231, 76, 60, 0.12)" },
};

async function fetchRecord() {
  loading.value = true;
  try {
    const res = await request.get(`/api/assessment/result/${recordId.value}`);
    record.value = res.data.data;
  } catch {
    ElMessage.error("加载测评结果失败");
  } finally {
    loading.value = false;
  }
}

function goHistory() {
  router.push(`/user/assessment/history/${record.value?.scaleType || "PHQ-9"}`);
}

function goHome() {
  router.push("/user/home");
}

function formatDate(dateStr: string) {
  return new Date(dateStr).toLocaleString("zh-CN", {
    year: "numeric", month: "2-digit", day: "2-digit",
    hour: "2-digit", minute: "2-digit",
    timeZone: "Asia/Shanghai",
  });
}

function initGauge() {
  const el = document.getElementById("gauge-chart");
  if (!el || !record.value) return;
  if (chartRef) chartRef.dispose();
  chartRef = echarts.init(el);

  const total = record.value.totalScore || 0;
  const maxScore = record.value.scaleType === "PHQ-9" ? 27 : 21;
  const ratio = total / maxScore;

  const option: echarts.EChartsOption = {
    series: [
      {
        type: "gauge",
        startAngle: 180,
        endAngle: 0,
        min: 0,
        max: maxScore,
        splitNumber: 5,
        radius: "100%",
        center: ["50%", "65%"],
        axisLine: {
          lineStyle: {
            width: 18,
            color: [[0.3, "#7DCEA0"], [0.5, "#FFD93D"], [0.75, "#E6A23C"], [1, "#F56C6C"]],
          },
        },
        pointer: { length: "60%", width: 5, itemStyle: { color: "#6C9BCF" } },
        axisTick: { length: 8, lineStyle: { color: "auto", width: 1.5 } },
        splitLine: { length: 14, lineStyle: { color: "auto", width: 2 } },
        axisLabel: { color: "#606266", fontSize: 12, distance: -28, formatter: "{value}" },
        detail: {
          valueAnimation: true,
          fontSize: 28,
          fontWeight: 700,
          color: "#2c3e50",
          formatter: "{value} 分",
          offsetCenter: [0, "20%"],
        },
        data: [{ value: total }],
      },
    ],
  };
  chartRef.setOption(option);
}

const meta = computed(() => RISK_META[record.value?.riskLevel || "normal"] || RISK_META.normal);

onMounted(() => {
  fetchRecord().then(() => {
    nextTick(() => initGauge());
  });
});
</script>

<template>
  <div class="result-page">
    <div v-if="loading" class="loading-card">加载中...</div>
    <div v-else-if="!record" class="empty-card">未找到测评记录</div>

    <template v-else>
      <!-- 页头 -->
      <div class="page-header">
        <el-button round @click="goHome">← 返回首页</el-button>
        <el-button round @click="goHistory">查看历史对比</el-button>
      </div>

      <!-- 主卡片 -->
      <div class="result-card">
        <!-- 量表名 & 风险标签 -->
        <div class="result-top">
          <div>
            <h1 class="result-title">{{ SCALE_NAMES[record.scaleType] || record.scaleType }}</h1>
            <p class="result-date">{{ formatDate(record.createTime) }}</p>
          </div>
          <div class="risk-badge" :style="{ background: meta.bgColor, color: meta.color }">
            {{ meta.label }}
          </div>
        </div>

        <!-- 仪表盘 -->
        <div id="gauge-chart" class="gauge-container" />

        <!-- 解读文本 -->
        <div class="interpretation-card">
          <p class="interpretation-label">测评解读</p>
          <p class="interpretation-text">{{ record.interpretation }}</p>
        </div>

        <!-- 基本信息 -->
        <div class="info-grid">
          <div class="info-item">
            <p class="info-label">量表类型</p>
            <p class="info-value">{{ record.scaleType }}</p>
          </div>
          <div class="info-item">
            <p class="info-label">总分</p>
            <p class="info-value score-value">{{ record.totalScore }} 分</p>
          </div>
          <div class="info-item">
            <p class="info-label">风险等级</p>
            <p class="info-value" :style="{ color: meta.color }">{{ meta.label }}</p>
          </div>
          <div class="info-item">
            <p class="info-label">答题耗时</p>
            <p class="info-value">{{ Math.floor((record.completionTime || 0) / 60) }} 分 {{ (record.completionTime || 0) % 60 }} 秒</p>
          </div>
        </div>
      </div>
    </template>
  </div>
</template>

<style scoped>
.result-page {
  max-width: 720px;
  margin: 0 auto;
}

.page-header {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 20px;
}

.loading-card, .empty-card {
  background: rgba(255, 255, 255, 0.92);
  border-radius: 16px;
  padding: 80px 28px;
  text-align: center;
  color: #8a9aac;
  font-size: 14px;
}

.result-card {
  background: rgba(255, 255, 255, 0.92);
  border-radius: 16px;
  padding: 32px 28px 28px;
  box-shadow: 0 2px 12px rgba(108, 155, 207, 0.06);
}

/* ===== 头部 ===== */
.result-top {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  margin-bottom: 8px;
}

.result-title {
  font-size: 22px;
  font-weight: 700;
  color: #2c3e50;
  margin: 0 0 4px;
}

.result-date {
  font-size: 13px;
  color: #8a9aac;
  margin: 0;
}

.risk-badge {
  display: inline-block;
  padding: 6px 16px;
  border-radius: 20px;
  font-size: 14px;
  font-weight: 700;
  white-space: nowrap;
}

/* ===== 仪表盘 ===== */
.gauge-container {
  width: 260px;
  height: 160px;
  margin: 16px auto 0;
}

/* ===== 解读 ===== */
.interpretation-card {
  margin-top: 24px;
  padding: 20px;
  border-radius: 12px;
  background: rgba(108, 155, 207, 0.05);
  border-left: 4px solid #6c9bcf;
}

.interpretation-label {
  font-size: 13px;
  font-weight: 600;
  color: #6c9bcf;
  margin: 0 0 8px;
}

.interpretation-text {
  font-size: 15px;
  color: #303133;
  line-height: 1.8;
  margin: 0;
}

/* ===== 信息网格 ===== */
.info-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 14px;
  margin-top: 24px;
}

.info-item {
  padding: 14px 16px;
  border-radius: 10px;
  background: #fafbfc;
  border: 1px solid #e8ecf1;
}

.info-label {
  font-size: 12px;
  color: #a0b0c0;
  margin: 0 0 4px;
}

.info-value {
  font-size: 16px;
  font-weight: 600;
  color: #303133;
  margin: 0;
}

.info-value.score-value {
  color: #6c9bcf;
  font-size: 20px;
}

@media (max-width: 480px) {
  .gauge-container {
    width: 220px;
    height: 140px;
  }
  .info-grid {
    grid-template-columns: 1fr;
  }
}
</style>
