<script setup lang="ts">
import { ref, onMounted, computed, nextTick } from "vue";
import { useRouter, useRoute } from "vue-router";
import { ElMessage, ElMessageBox } from "element-plus";
import * as echarts from "echarts";
import request from "@/api/index";

const router = useRouter();
const route = useRoute();

interface AssessmentRecord {
  id: number;
  scaleType: string;
  totalScore: number;
  scoreDetail?: string;
  interpretation: string;
  riskLevel: string;
  completionTime?: number;
  createTime: string;
}
const recordId = ref<number>(Number(route.params.id));
const record = ref<AssessmentRecord | null>(null);
const loading = ref(false);
let chartRef: echarts.ECharts | null = null;

const SCALE_NAMES: Record<string, string> = {
  "PHQ-9": "PHQ-9 抑郁筛查量表",
  "GAD-7": "GAD-7 焦虑筛查量表",
};

const RISK_META: Record<string, { label: string; color: string; bgColor: string }> = {
  normal:            { label: "无异常", color: "#4f7f65", bgColor: "rgba(79, 127, 101, 0.12)" },
  mild:              { label: "轻度",   color: "#b58b3d", bgColor: "rgba(255, 217, 61, 0.12)" },
  moderate:          { label: "中度",   color: "#a9773e", bgColor: "rgba(230, 162, 60, 0.12)" },
  "moderately-severe": { label: "中重度", color: "#b5443e", bgColor: "rgba(181, 68, 62, 0.12)" },
  severe:            { label: "重度",   color: "#b5443e", bgColor: "rgba(231, 76, 60, 0.12)" },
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
            color: [[0.3, "#4f7f65"], [0.5, "#b58b3d"], [0.75, "#a9773e"], [1, "#b5443e"]],
          },
        },
        pointer: { length: "60%", width: 5, itemStyle: { color: "#2f6b62" } },
        axisTick: { length: 8, lineStyle: { color: "auto", width: 1.5 } },
        splitLine: { length: 14, lineStyle: { color: "auto", width: 2 } },
        axisLabel: { color: "#4f5f59", fontSize: 12, distance: -28, formatter: "{value}" },
        detail: {
          valueAnimation: true,
          fontSize: 28,
          fontWeight: 700,
          color: "#1f2d2a",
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

const actionPlan = computed(() => {
  const level = record.value?.riskLevel || "normal";
  if (level === "severe" || level === "moderately-severe") {
    return [
      { title: "尽快联系专业人员", desc: "建议预约心理科、精神科或当地心理援助机构进行进一步评估。" },
      { title: "不要独自承受", desc: "把感受告诉可信任的人，避免长时间独处。" },
      { title: "如有紧急危险", desc: "立即拨打 120、110 或前往就近医院急诊。" },
    ];
  }
  if (level === "moderate") {
    return [
      { title: "安排一次专业咨询", desc: "当前结果提示症状已影响生活，建议寻求心理咨询师或医生帮助。" },
      { title: "持续记录情绪变化", desc: "连续记录睡眠、情绪和压力事件，便于后续评估。" },
      { title: "保持规律作息", desc: "优先保证睡眠、饮食和适度运动。" },
    ];
  }
  return [
    { title: "继续观察情绪变化", desc: "保持规律记录，关注情绪是否持续超过两周。" },
    { title: "使用日常调节方法", desc: "可以尝试呼吸训练、正念、运动和与可信任的人交流。" },
    { title: "必要时再次测评", desc: "如症状加重或影响生活，请及时寻求专业帮助。" },
  ];
});

function showHelp() {
  ElMessageBox.alert(
    `<div style="text-align:left;line-height:2">
      <p>全国心理援助热线：<strong>400-161-9995</strong></p>
      <p>北京心理危机研究与干预中心：<strong>010-82951332</strong></p>
      <p>生命热线：<strong>400-821-1215</strong></p>
      <p style="font-size: 14px;color:#6b7973;">如遇紧急危险，请立即拨打 120 或前往就近医院急诊。</p>
    </div>`,
    "专业帮助",
    { dangerouslyUseHTMLString: true, confirmButtonText: "我知道了" }
  );
}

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

        <div class="action-plan">
          <div class="action-plan-head"><h3>下一步建议</h3><el-button v-if="record.riskLevel === 'moderate' || record.riskLevel === 'moderately-severe' || record.riskLevel === 'severe'" type="danger" plain round @click="showHelp">查看专业帮助</el-button></div>
          <div class="action-grid"><div v-for="(item, index) in actionPlan" :key="item.title" class="action-item"><span>{{ index + 1 }}</span><div><strong>{{ item.title }}</strong><p>{{ item.desc }}</p></div></div></div>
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
  color: #6b7973;
  font-size: 14px;
}

.result-card {
  background: rgba(255, 255, 255, 0.92);
  border-radius: 16px;
  padding: 32px 28px 28px;
  box-shadow: 0 2px 12px rgba(47, 107, 98, 0.06);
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
  color: #1f2d2a;
  margin: 0 0 4px;
}

.result-date {
  font-size: 14px;
  color: #6b7973;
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
  background: rgba(47, 107, 98, 0.05);
  border-left: 4px solid #2f6b62;
}

.interpretation-label {
  font-size: 14px;
  font-weight: 600;
  color: #2f6b62;
  margin: 0 0 8px;
}

.interpretation-text {
  font-size: 15px;
  color: #1f2d2a;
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
  background: #fffdf9;
  border: 1px solid #dfe4de;
}

.info-label {
  font-size: 13px;
  color: #6b7973;
  margin: 0 0 4px;
}

.info-value {
  font-size: 16px;
  font-weight: 600;
  color: #1f2d2a;
  margin: 0;
}

.info-value.score-value {
  color: #2f6b62;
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

.action-plan {
  margin-top: 24px;
  padding: 20px;
  border: 1px solid var(--mb-border);
  border-radius: var(--mb-radius-lg);
  background: #fff;
}

.action-plan-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 14px;
}

.action-plan-head h3 {
  margin: 0;
  color: var(--mb-text);
  font-size: 16px;
}

.action-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
}

.action-item {
  display: flex;
  gap: 10px;
  padding: 14px;
  border-radius: var(--mb-radius);
  background: var(--mb-bg);
}

.action-item > span {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 24px;
  height: 24px;
  flex: 0 0 auto;
  border-radius: 50%;
  color: #fff;
  background: var(--mb-primary);
  font-size: 13px;
  font-weight: 700;
}

.action-item strong { color: var(--mb-text); font-size: 14px; }
.action-item p { margin: 5px 0 0; color: var(--mb-text-secondary); font-size: 13px; line-height: 1.6; }

@media (max-width: 680px) {
  .action-plan-head { align-items: flex-start; flex-direction: column; }
  .action-grid { grid-template-columns: 1fr; }
}
/* Final visual pass */
.result-page { max-width: 780px; }
.result-card, .loading-card, .empty-card { border: 1px solid var(--mb-border); border-radius: var(--mb-radius-lg); background: var(--mb-card); box-shadow: none; }
.result-card { padding: 28px; }
.result-title { color: var(--mb-text); font-size: 24px; font-weight: 650; }
.result-date { color: var(--mb-text-muted); }
.risk-badge { border-radius: 4px; font-size: 14px; }
.interpretation-card { margin-top: 20px; padding: 18px; border: 1px solid var(--mb-border); border-left: 3px solid var(--mb-primary); border-radius: 6px; background: var(--mb-primary-soft); }
.interpretation-label { color: var(--mb-primary-dark); }
.interpretation-text { color: var(--mb-text-secondary); font-size: 14px; }
.info-grid { gap: 10px; }
.info-item { padding: 13px 14px; border-radius: 8px; background: var(--mb-surface-muted); border: 1px solid var(--mb-border); }
.info-label { color: var(--mb-text-muted); }
.info-value { color: var(--mb-text); font-size: 15px; }
.info-value.score-value { color: var(--mb-primary); }
.action-plan { padding: 18px; border-radius: var(--mb-radius); background: var(--mb-card); }
.action-item { border-radius: 8px; background: var(--mb-surface-muted); }
.action-item > span { border-radius: 6px; background: var(--mb-primary); }
</style>
