<script setup lang="ts">
import { ref, onMounted, nextTick, onUnmounted } from "vue";
import { useRouter, onBeforeRouteUpdate } from "vue-router";
import { useUserStore } from "@/stores/user";
import { ChatDotRound, EditPen, Document, Calendar, Sunny, WarningFilled } from "@element-plus/icons-vue";
import { ElMessageBox, ElMessage } from "element-plus";
import * as echarts from "echarts";
import request from "@/api/index";

const router = useRouter();
const userStore = useUserStore();

// ===== 时间问候 =====
const now = new Date();
const hour = now.getHours();
const greeting = hour < 6 ? "凌晨好" : hour < 9 ? "早上好" : hour < 12 ? "上午好"
  : hour < 14 ? "中午好" : hour < 18 ? "下午好" : "晚上好";

const dateStr = now.toLocaleDateString("zh-CN", {
  year: "numeric", month: "long", day: "numeric", weekday: "long",
  timeZone: "Asia/Shanghai",
});

// ===== 随机暖心话 =====
const quotes = [
  "每一次记录，都是对自己的温柔关照",
  "你的感受很重要，值得被认真对待",
  "允许自己不完美，也是一种勇气",
  "慢慢来，你已经在变好的路上了",
  "今天也辛苦啦，给自己一个微笑吧",
  "每一个微小的进步，都值得被看见",
  "照顾好自己，就是最了不起的事",
];
const randomQuote = ref(quotes[Math.floor(Math.random() * quotes.length)]);

// ===== 正念小知识 =====
const mindfulnessTips = [
  "正念呼吸法：深吸气4秒，屏息4秒，慢呼气6秒，重复3次。",
  "每天写下三件感恩的小事，能有效提升幸福感。",
  "接纳情绪而非对抗它——'我看见你在焦虑'比'别焦虑了'更有力量。",
  "5-4-3-2-1 接地法：说出5个看到的、4个触摸到的、3个听到的、2个闻到的、1个尝到的。",
  "身体扫描：从头顶到脚趾，依次感受每个部位的放松。",
];
const todayTip = ref(mindfulnessTips[Math.floor(Math.random() * mindfulnessTips.length)]);

// ===== 功能卡片 =====
const featureCards = [
  {
    icon: ChatDotRound,
    iconColor: "#6C9BCF",
    bgColor: "rgba(108, 155, 207, 0.10)",
    title: "AI 对话疏导",
    desc: "向你的专属倾听者倾诉",
    btnText: "立刻倾诉",
    route: "/user/chat",
  },
  {
    icon: EditPen,
    iconColor: "#7DCEA0",
    bgColor: "rgba(125, 206, 160, 0.10)",
    title: "情绪打卡",
    desc: "记录这一刻的真实感受",
    btnText: "去打卡",
    route: "/user/checkin",
  },
  {
    icon: Document,
    iconColor: "#A683DA",
    bgColor: "rgba(166, 131, 218, 0.10)",
    title: "心理测评",
    desc: "科学量表，了解心理状态",
    btnText: "开始测评",
    route: "/user/assessment",
  },
];

function goRoute(path: string) {
  router.push(path);
}

// ===== 从 API 获取真实数据 =====
interface TrendItem {
  date: string;
  intensity: number;
}

interface TagItem {
  name: string;
  value: number;
}

const trendData = ref<TrendItem[]>([]);
const tagData = ref<TagItem[]>([]);
const loading = ref(true);

async function fetchEmotionData() {
  loading.value = true;
  try {
    const [trendRes, tagRes] = await Promise.all([
      request.get("/api/emotion/trend", { params: { days: 7 } }),
      request.get("/api/emotion/tags", { params: { days: 7 } }),
    ]);

    // 响应拦截器已处理 code === 200 逻辑，data 为 { code, msg, data }
    const trendBody = trendRes.data;
    const tagBody = tagRes.data;

    if (trendBody.code === 200 && Array.isArray(trendBody.data)) {
      trendData.value = trendBody.data;
    }
    if (tagBody.code === 200 && Array.isArray(tagBody.data)) {
      tagData.value = tagBody.data;
    }

    // 数据加载完毕后重新渲染图表
    nextTick(() => {
      initCharts();
    });
  } catch (e: unknown) {
    const msg = e instanceof Error ? e.message : "获取情绪数据失败";
    ElMessage.warning(msg);
  } finally {
    loading.value = false;
  }
}


// ===== ECharts =====
let chartLine: echarts.ECharts | null = null;
let chartBar: echarts.ECharts | null = null;

function initCharts() {
  // --- 折线图（情绪趋势）---
  const lineEl = document.getElementById("mood-line-chart");
  if (lineEl) {
    if (chartLine) chartLine.dispose();
    chartLine = echarts.init(lineEl);
  chartLine.setOption({
    tooltip: { trigger: "axis" },
    grid: { left: 40, right: 16, top: 16, bottom: 24 },
    xAxis: {
      type: "category",
      data: trendData.value.map((d) => d.date.slice(5)),
      axisLine: { show: false },
      axisTick: { show: false },
      axisLabel: { color: "#909399", fontSize: 12 },
    },
    yAxis: {
      type: "value",
      min: 0,
      max: 5,
      splitLine: { lineStyle: { color: "#f0f2f5", type: "dashed" } },
      axisLabel: { color: "#909399", fontSize: 11 },
    },
    series: [
      {
        type: "line",
        smooth: true,
        symbol: "circle",
        symbolSize: 8,
        data: trendData.value.map((d) => d.intensity),
        lineStyle: { color: "#7DCEA0", width: 3 },
        itemStyle: { color: "#7DCEA0" },
        areaStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: "rgba(125, 206, 160, 0.30)" },
            { offset: 1, color: "rgba(125, 206, 160, 0.02)" },
          ]),
        },
      },
    ],
  });
  }

  // --- 柱状图（情绪标签统计）---
  const barEl = document.getElementById("mood-bar-chart");
  if (barEl) {
    if (chartBar) chartBar.dispose();
    chartBar = echarts.init(barEl);
  chartBar.setOption({
    tooltip: { trigger: "axis" },
    grid: { left: 50, right: 36, top: 16, bottom: 24 },
    xAxis: {
      type: "category",
      data: tagData.value.map((d) => d.name),
      axisLine: { show: false },
      axisTick: { show: false },
      axisLabel: {
        color: "#909399",
        fontSize: 12,
        interval: 0,
        rotate: tagData.value.length > 5 ? 30 : 0,
      },
    },
    yAxis: {
      type: "value",
      min: 0,
      splitLine: { lineStyle: { color: "#f0f2f5", type: "dashed" } },
      axisLabel: { color: "#909399", fontSize: 11 },
    },
    series: [
      {
        type: "bar",
        barWidth: 32,
        borderRadius: [4, 4, 0, 0],
        data: tagData.value.map((d) => ({
          value: d.value,
          itemStyle: { color: "#6C9BCF" },
        })),
      },
    ],
  });
}
}

function handleResize() {
  chartLine?.resize();
  chartBar?.resize();
}

// ===== 紧急求助 =====
function showEmergency() {
  ElMessageBox.alert(
    `<div style="text-align:left;line-height:2">
      <p style="font-weight:600;color:#e74c3c;">如果你正经历心理危机，请立即拨打以下电话：</p>
      <p>📞 <strong>全国心理援助热线</strong>：400-161-9995</p>
      <p>📞 <strong>北京心理危机研究与干预中心</strong>：010-82951332</p>
      <p>📞 <strong>生命热线</strong>：400-821-1215</p>
      <p style="margin-top:12px;font-size:13px;color:#999;">他们24小时在线，随时愿意倾听。</p>
    </div>`,
    "专业心理援助",
    { dangerouslyUseHTMLString: true, confirmButtonText: "我知道了" }
  );
}

onMounted(() => {
  fetchEmotionData();
  window.addEventListener("resize", handleResize);
});

/** 路由变化时重新获取数据 */


onBeforeRouteUpdate((to, from) => {
  if (to.path === "/user/home" && from.path !== "/user/home") {
    fetchEmotionData();
  }
});

onUnmounted(() => {
  window.removeEventListener("resize", handleResize);
  chartLine?.dispose();
  chartBar?.dispose();
});
</script>

<template>
  <div class="dashboard">
    <!-- ===== 欢迎区 ===== -->
    <section class="welcome-section">
      <div class="welcome-text">
        <h1 class="greeting">{{ greeting }}，<span class="user-name">{{ userStore.username || "用户" }}</span></h1>
        <p class="quote">{{ randomQuote }}</p>
      </div>
      <div class="date-badge">
        <el-icon style="margin-right:6px;font-size:15px;"><Calendar /></el-icon>
        {{ dateStr }}
      </div>
    </section>

    <section class="safety-banner" @click="showEmergency">
      <div class="safety-icon"><el-icon :size="23"><WarningFilled /></el-icon></div>
      <div class="safety-copy">
        <strong>如果此刻有伤害自己的想法，请立即寻求专业帮助</strong>
        <span>平台提供 24 小时心理援助热线与危机干预指引</span>
      </div>
      <el-button type="danger" round plain>查看援助方式</el-button>
    </section>

    <!-- ===== 核心功能三卡片 ===== -->
    <section class="feature-cards">
      <div
        v-for="card in featureCards"
        :key="card.title"
        class="feature-card"
        @click="goRoute(card.route)"
      >
        <div class="card-icon" :style="{ background: card.bgColor, color: card.iconColor }">
          <el-icon :size="28"><component :is="card.icon" /></el-icon>
        </div>
        <h3 class="card-title">{{ card.title }}</h3>
        <p class="card-desc">{{ card.desc }}</p>
        <el-button
          class="card-btn"
          :style="{ '--btn-color': card.iconColor }"
          round
          @click.stop="goRoute(card.route)"
        >
          {{ card.btnText }}
        </el-button>
      </div>
    </section>

    <!-- ===== 数据概览区 ===== -->
    <section class="data-section">
      <div class="data-card chart-card">
        <h3 class="chart-title">
          最近 7 天情绪趋势
          <el-tag v-if="loading" size="small" type="info" effect="plain" style="margin-left:8px;">加载中...</el-tag>
        </h3>
        <div v-if="!loading && trendData.length === 0" class="empty-state">
          <el-icon :size="40" color="#c0c4cc"><EditPen /></el-icon>
          <p class="empty-text">暂无情绪数据，快去写第一篇日记吧</p>
          <el-button size="small" round type="primary" @click="goRoute('/user/checkin')">去打卡</el-button>
        </div>
        <div v-else id="mood-line-chart" class="chart-container" />
      </div>
      <div class="data-card chart-card">
        <h3 class="chart-title">
          本周情绪标签统计
          <el-tag v-if="loading" size="small" type="info" effect="plain" style="margin-left:8px;">加载中...</el-tag>
        </h3>
        <div v-if="!loading && tagData.length === 0" class="empty-state">
          <el-icon :size="40" color="#c0c4cc"><EditPen /></el-icon>
          <p class="empty-text">暂无情绪数据，快去写第一篇日记吧</p>
          <el-button size="small" round type="primary" @click="goRoute('/user/checkin')">去打卡</el-button>
        </div>
        <div v-else id="mood-bar-chart" class="chart-container" />
      </div>
    </section>

    <!-- ===== 底部区域 ===== -->
    <section class="bottom-section">
      <div class="tip-card">
        <div class="tip-left">
          <el-icon :size="22" color="#6C9BCF"><Sunny /></el-icon>
        </div>
        <div class="tip-right">
          <p class="tip-label">今日正念小知识</p>
          <p class="tip-text">{{ todayTip }}</p>
        </div>
      </div>

    </section>
  </div>
</template>

<style scoped>
.dashboard {
  max-width: 1100px;
  margin: 0 auto;
}

/* ===== 欢迎区 ===== */
.welcome-section {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  margin-bottom: 28px;
  gap: 16px;
}

.welcome-text {
  flex: 1;
}

.greeting {
  font-size: 30px;
  font-weight: 700;
  color: #2c3e50;
  margin: 0 0 8px;
  letter-spacing: 1px;
}

.user-name {
  background: linear-gradient(135deg, #6c9bcf, #7dcea0);
  -webkit-background-clip: text;
  background-clip: text;
  -webkit-text-fill-color: transparent;
}

.quote {
  font-size: 16px;
  color: #8a9aac;
  margin: 0;
  letter-spacing: 0.5px;
}

.date-badge {
  display: flex;
  align-items: center;
  white-space: nowrap;
  padding: 8px 16px;
  background: rgba(108, 155, 207, 0.08);
  border-radius: 20px;
  font-size: 14px;
  color: #6c9bcf;
  font-weight: 500;
  flex-shrink: 0;
}

/* ===== 核心功能三卡片 ===== */
.feature-cards {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 20px;
  margin-bottom: 28px;
}

.feature-card {
  background: #fff;
  border-radius: 12px;
  padding: 28px 24px 24px;
  text-align: center;
  box-shadow: 0 2px 8px rgba(108, 155, 207, 0.06);
  cursor: pointer;
  transition: all 0.3s ease;
}

.feature-card:hover {
  transform: translateY(-4px);
  box-shadow: 0 8px 24px rgba(108, 155, 207, 0.12);
}

.card-icon {
  width: 56px;
  height: 56px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 14px;
  margin: 0 auto 16px;
}

.card-title {
  font-size: 18px;
  font-weight: 700;
  color: #2c3e50;
  margin: 0 0 8px;
}

.card-desc {
  font-size: 14px;
  color: #8a9aac;
  margin: 0 0 18px;
  line-height: 1.5;
}

.card-btn {
  padding: 8px 24px;
  font-size: 13px;
  font-weight: 600;
  color: var(--btn-color, #6c9bcf);
  border: 1.5px solid var(--btn-color, #6c9bcf);
  background: transparent;
  transition: all 0.25s;
}

.card-btn:hover {
  color: #fff;
  background: var(--btn-color, #6c9bcf);
}

/* ===== 数据概览区 ===== */
.data-section {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 20px;
  margin-bottom: 28px;
}

.data-card {
  background: #fff;
  border-radius: 12px;
  padding: 20px;
  box-shadow: 0 2px 8px rgba(108, 155, 207, 0.06);
}

.chart-title {
  font-size: 15px;
  font-weight: 600;
  color: #303133;
  margin: 0 0 12px;
}

.chart-container {
  width: 100%;
  height: 200px;
}

.empty-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  height: 200px;
  gap: 10px;
}

.empty-text {
  font-size: 14px;
  color: #c0c4cc;
  margin: 0;
}

/* ===== 底部区域 ===== */
.bottom-section {
  display: grid;
  grid-template-columns: 1fr auto;
  gap: 20px;
  align-items: stretch;
}

.tip-card {
  display: flex;
  align-items: flex-start;
  gap: 14px;
  background: #fff;
  border-radius: 12px;
  padding: 20px;
  box-shadow: 0 2px 8px rgba(108, 155, 207, 0.06);
}

.tip-left {
  width: 40px;
  height: 40px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: rgba(108, 155, 207, 0.08);
  border-radius: 10px;
  flex-shrink: 0;
}

.tip-right {
  flex: 1;
}

.tip-label {
  font-size: 13px;
  font-weight: 600;
  color: #6c9bcf;
  margin: 0 0 4px;
}

.tip-text {
  font-size: 14px;
  color: #606266;
  margin: 0;
  line-height: 1.6;
}

.emergency-card {
  display: flex;
  align-items: center;
  gap: 10px;
  background: linear-gradient(135deg, #e74c3c, #c0392b);
  border-radius: 12px;
  padding: 20px 24px;
  color: #fff;
  font-size: 15px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.3s ease;
  white-space: nowrap;
  box-shadow: 0 2px 8px rgba(231, 76, 60, 0.2);
}

.emergency-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 6px 20px rgba(231, 76, 60, 0.3);
}

/* ===== 响应式 ===== */
@media (max-width: 820px) {
  .feature-cards,
  .data-section {
    grid-template-columns: 1fr;
  }

  .bottom-section {
    grid-template-columns: 1fr;
  }

  .greeting {
    font-size: 24px;
  }

  .welcome-section {
    flex-direction: column;
  }
}

.safety-banner {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-bottom: 24px;
  padding: 16px 18px;
  border: 1px solid rgba(217, 92, 92, 0.22);
  border-radius: var(--mb-radius-lg);
  background: linear-gradient(135deg, #fff7f7, #fffdf8);
  box-shadow: var(--mb-shadow-sm);
  cursor: pointer;
}

.safety-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 44px;
  height: 44px;
  flex: 0 0 auto;
  border-radius: 13px;
  color: var(--mb-danger);
  background: rgba(217, 92, 92, 0.12);
}

.safety-copy {
  flex: 1;
  min-width: 0;
}

.safety-copy strong {
  display: block;
  color: var(--mb-text);
  font-size: 14px;
}

.safety-copy span {
  display: block;
  margin-top: 4px;
  color: var(--mb-text-muted);
  font-size: 12px;
}

.feature-card,
.data-card {
  border: 1px solid var(--mb-border);
  border-radius: var(--mb-radius-lg);
  box-shadow: var(--mb-shadow-sm);
}

.feature-card:hover {
  box-shadow: var(--mb-shadow);
}

.bottom-section {
  grid-template-columns: 1fr;
}

@media (max-width: 768px) {
  .safety-banner {
    align-items: flex-start;
    flex-wrap: wrap;
  }

  .safety-banner .el-button {
    width: 100%;
  }
}</style>
