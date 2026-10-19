<script setup lang="ts">
import { ref, onMounted, nextTick, onUnmounted } from "vue";
import { useRouter, onBeforeRouteUpdate } from "vue-router";
import { useUserStore } from "@/stores/user";
import { ArrowRight, ChatDotRound, Document, EditPen, Sunny, WarningFilled } from "@element-plus/icons-vue";
import AppButton from "@/components/common/AppButton.vue";
import AppEmptyState from "@/components/common/AppEmptyState.vue";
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

// ===== 快捷入口 =====
const featureCards = [
  {
    icon: ChatDotRound,
    title: "AI 对话疏导",
    desc: "整理此刻的感受，从一句话开始",
    btnText: "继续对话",
    route: "/user/chat",
    tone: "primary",
  },
  {
    icon: EditPen,
    title: "情绪打卡",
    desc: "记下今天真实的状态",
    btnText: "开始记录",
    route: "/user/checkin",
    tone: "sage",
  },
  {
    icon: Document,
    title: "心理测评",
    desc: "用标准量表了解当前状态",
    btnText: "查看测评",
    route: "/user/assessment",
    tone: "clay",
  },
];
const primaryAction = featureCards[0]!;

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
      axisLabel: { color: "#6b7973", fontSize: 12 },
    },
    yAxis: {
      type: "value",
      min: 0,
      max: 5,
      splitLine: { lineStyle: { color: "#e7ebe6", type: "dashed" } },
      axisLabel: { color: "#6b7973", fontSize: 11 },
    },
    series: [
      {
        type: "line",
        smooth: true,
        symbol: "circle",
        symbolSize: 8,
        data: trendData.value.map((d) => d.intensity),
        lineStyle: { color: "#245b52", width: 3 },
        itemStyle: { color: "#245b52" },
        areaStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: "rgba(47, 107, 98, 0.20)" },
            { offset: 1, color: "rgba(47, 107, 98, 0.02)" },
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
        color: "#6b7973",
        fontSize: 12,
        interval: 0,
        rotate: tagData.value.length > 5 ? 30 : 0,
      },
    },
    yAxis: {
      type: "value",
      min: 0,
      splitLine: { lineStyle: { color: "#e7ebe6", type: "dashed" } },
      axisLabel: { color: "#6b7973", fontSize: 11 },
    },
    series: [
      {
        type: "bar",
        barWidth: 32,
        borderRadius: [4, 4, 0, 0],
        data: tagData.value.map((d) => ({
          value: d.value,
          itemStyle: { color: "#245b52" },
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
      <p style="margin-top:12px;font-size: 14px;color:#999;">他们24小时在线，随时愿意倾听。</p>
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
    <header class="welcome-section">
      <div>
        <p class="welcome-kicker">{{ dateStr }}</p>
        <h1>{{ greeting }}，<span>{{ userStore.username || "用户" }}</span></h1>
        <p class="welcome-quote">{{ randomQuote }}</p>
      </div>
      <span class="welcome-mark">DAILY RECORD</span>
    </header>

    <section class="support-line" @click="showEmergency">
      <span class="support-icon"><el-icon><WarningFilled /></el-icon></span>
      <p>
        <strong>如果你此刻有伤害自己的想法，请优先联系专业援助。</strong>
        <span>平台提供 24 小时心理援助热线与危机干预指引。</span>
      </p>
      <button type="button">查看援助方式</button>
    </section>

    <section class="workbench-grid">
      <article class="primary-section">
        <span class="section-label">优先入口</span>
        <div class="primary-heading">
          <span class="action-index">01</span>
          <div>
            <h2>{{ primaryAction.title }}</h2>
            <p>{{ primaryAction.desc }}</p>
          </div>
        </div>
        <div class="primary-actions">
          <AppButton variant="primary" @click="goRoute(primaryAction.route)">{{ primaryAction.btnText }}</AppButton>
          <span>从一句话开始，不需要先整理好情绪。</span>
        </div>
        <div class="recent-note">
          <span>最近一次对话</span>
          <p>我们可以先从最具体的那件事说起。</p>
        </div>
      </article>

      <nav class="secondary-stack" aria-label="其他快捷入口">
        <button
          v-for="(card, index) in featureCards.slice(1)"
          :key="card.title"
          type="button"
          class="secondary-row"
          @click="goRoute(card.route)"
        >
          <span class="action-index">{{ String(index + 2).padStart(2, "0") }}</span>
          <span class="secondary-copy">
            <strong>{{ card.title }}</strong>
            <p>{{ card.desc }}</p>
          </span>
          <el-icon><ArrowRight /></el-icon>
        </button>
      </nav>
    </section>

    <section class="data-grid">
      <section class="data-panel">
        <header class="panel-head">
          <div>
            <span class="section-label">情绪记录</span>
            <h2>最近 7 天情绪趋势</h2>
          </div>
          <span v-if="loading" class="panel-meta">加载中</span>
        </header>

        <AppEmptyState
          v-if="!loading && trendData.length === 0"
          compact
          title="还没有情绪记录"
          description="完成第一次打卡后，这里会开始形成你的情绪轨迹。"
        >
          <template #actions>
            <AppButton size="sm" @click="goRoute('/user/checkin')">去打卡</AppButton>
          </template>
        </AppEmptyState>
        <div v-else id="mood-line-chart" class="chart-container" />
      </section>

      <section class="data-panel">
        <header class="panel-head">
          <div>
            <span class="section-label">一周回顾</span>
            <h2>情绪标签统计</h2>
          </div>
          <span v-if="loading" class="panel-meta">加载中</span>
        </header>

        <AppEmptyState
          v-if="!loading && tagData.length === 0"
          compact
          title="暂无标签数据"
          description="记录情绪时添加标签，会更容易看见重复出现的主题。"
        >
          <template #actions>
            <AppButton size="sm" @click="goRoute('/user/checkin')">去记录</AppButton>
          </template>
        </AppEmptyState>
        <div v-else id="mood-bar-chart" class="chart-container" />
      </section>
    </section>

    <section class="insight-row">
      <div class="insight-card">
        <span class="insight-icon"><el-icon><Sunny /></el-icon></span>
        <div>
          <span class="section-label">今日练习</span>
          <p>{{ todayTip }}</p>
        </div>
      </div>
      <button class="insight-link" type="button" @click="goRoute('/user/trends')">
        <span>查看完整历史趋势</span>
        <el-icon><ArrowRight /></el-icon>
      </button>
    </section>
  </div>
</template>

<style scoped>
.dashboard {
  width: 100%;
  max-width: 1180px;
  margin: 0 auto;
}

.welcome-section {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 24px;
  padding: 2px 0 18px;
  border-bottom: 1px solid var(--mb-border-strong);
}

.welcome-kicker {
  margin: 0 0 6px;
  color: var(--mb-text-muted);
  font-size: 13px;
}

.welcome-section h1 {
  margin: 0;
  color: var(--mb-text);
  font-size: 26px;
  font-weight: 620;
  letter-spacing: -0.7px;
}

.welcome-section h1 span {
  color: var(--mb-primary);
}

.welcome-quote {
  margin: 7px 0 0;
  color: var(--mb-text-muted);
  font-size: 13px;
}

.welcome-mark {
  color: var(--mb-text-muted);
  font-family: "Consolas", monospace;
  font-size: 13px;
  letter-spacing: 1px;
}

.support-line {
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 9px 0 9px 11px;
  border-left: 2px solid var(--mb-danger);
  color: var(--mb-danger);
  cursor: pointer;
}

.support-icon {
  display: flex;
  align-items: center;
  flex: 0 0 auto;
  font-size: 14px;
}

.support-line p {
  display: flex;
  align-items: baseline;
  gap: 8px;
  flex: 1;
  min-width: 0;
  margin: 0;
}

.support-line strong {
  color: #7d3732;
  font-size: 13px;
  font-weight: 600;
}

.support-line p span {
  color: var(--mb-text-muted);
  font-size: 13px;
}

.support-line button {
  flex: 0 0 auto;
  padding: 0;
  border: 0;
  border-bottom: 1px solid currentColor;
  color: var(--mb-danger);
  background: transparent;
  font-size: 13px;
  cursor: pointer;
}

.workbench-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.18fr) minmax(280px, 0.82fr);
  gap: 32px;
  margin-top: 28px;
}

.primary-section {
  min-width: 0;
}

.section-label {
  display: block;
  margin-bottom: 5px;
  color: var(--mb-text-muted);
  font-size: 13px;
  font-weight: 650;
  letter-spacing: 0.65px;
}

.primary-heading {
  display: grid;
  grid-template-columns: 30px minmax(0, 1fr);
  gap: 10px;
  padding-top: 12px;
  border-top: 1px solid var(--mb-border-strong);
}

.action-index {
  color: var(--mb-text-muted);
  font-family: "Consolas", monospace;
  font-size: 13px;
}

.primary-heading h2 {
  margin: 0;
  color: var(--mb-text);
  font-size: 22px;
  font-weight: 620;
  letter-spacing: -0.4px;
}

.primary-heading p {
  max-width: 520px;
  margin: 7px 0 0;
  color: var(--mb-text-secondary);
  font-size: 13px;
  line-height: 1.65;
}

.primary-actions {
  display: flex;
  align-items: center;
  gap: 12px;
  margin: 18px 0 0 40px;
}

.primary-actions > span {
  color: var(--mb-text-muted);
  font-size: 13px;
}

.recent-note {
  margin: 24px 0 0 40px;
  padding: 12px 0 12px 12px;
  border-left: 2px solid var(--mb-border-strong);
}

.recent-note span {
  color: var(--mb-text-muted);
  font-size: 13px;
  font-weight: 600;
  letter-spacing: 0.4px;
}

.recent-note p {
  margin: 5px 0 0;
  color: var(--mb-text-secondary);
  font-size: 13px;
  line-height: 1.6;
}

.secondary-stack {
  border-top: 1px solid var(--mb-border-strong);
}

.secondary-row {
  display: grid;
  grid-template-columns: 30px minmax(0, 1fr) auto;
  gap: 10px;
  align-items: center;
  width: 100%;
  padding: 15px 0;
  border: 0;
  border-bottom: 1px solid var(--mb-border);
  color: var(--mb-text);
  background: transparent;
  text-align: left;
  cursor: pointer;
}

.secondary-row:hover {
  color: var(--mb-primary);
}

.secondary-copy {
  min-width: 0;
}

.secondary-copy strong {
  display: block;
  color: inherit;
  font-size: 14px;
  font-weight: 600;
}

.secondary-copy p {
  margin: 4px 0 0;
  color: var(--mb-text-muted);
  font-size: 13px;
  line-height: 1.5;
}

.data-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.25fr) minmax(300px, 0.75fr);
  gap: 32px;
  margin-top: 34px;
}

.data-panel {
  min-width: 0;
  border-top: 1px solid var(--mb-border-strong);
}

.panel-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 14px;
  padding: 10px 0;
  border-bottom: 1px solid var(--mb-border);
}

.panel-head h2 {
  margin: 0;
  color: var(--mb-text);
  font-size: 14px;
  font-weight: 600;
}

.panel-meta {
  color: var(--mb-text-muted);
  font-family: "Consolas", monospace;
  font-size: 13px;
}

.chart-container {
  width: 100%;
  height: 250px;
}

.insight-row {
  display: flex;
  align-items: stretch;
  gap: 24px;
  margin-top: 28px;
  padding: 12px 0;
  border-top: 1px solid var(--mb-border-strong);
  border-bottom: 1px solid var(--mb-border);
}

.insight-card {
  display: flex;
  align-items: flex-start;
  gap: 9px;
  flex: 1;
}

.insight-icon {
  display: flex;
  align-items: center;
  color: var(--mb-accent);
  font-size: 15px;
}

.insight-card p {
  margin: 0;
  color: var(--mb-text-secondary);
  font-size: 13px;
  line-height: 1.6;
}

.insight-link {
  display: flex;
  align-items: center;
  gap: 20px;
  min-width: 180px;
  padding: 0;
  border: 0;
  color: var(--mb-primary);
  background: transparent;
  font-size: 13px;
  cursor: pointer;
}

/* Dashboard interactions */
.secondary-row { transition: color 0.16s ease, background-color 0.16s ease, padding-left 0.16s ease; }
.secondary-row:hover { padding-left: 4px; background: var(--mb-surface-muted); }
.secondary-row .el-icon { transition: transform 0.16s ease; }
.secondary-row:hover .el-icon { transform: translateX(3px); }
.recent-note { transition: border-color 0.18s ease; }
.recent-note:hover { border-left-color: var(--mb-primary); }
.primary-section, .secondary-stack, .data-panel { animation: mb-dashboard-enter 0.36s ease both; }
.secondary-stack { animation-delay: 0.06s; }
.data-grid .data-panel:nth-child(1) { animation-delay: 0.12s; }
.data-grid .data-panel:nth-child(2) { animation-delay: 0.18s; }
@keyframes mb-dashboard-enter { from { opacity: 0; transform: translateY(8px); } to { opacity: 1; transform: translateY(0); } }
@media (max-width: 900px) {
  .workbench-grid,
  .data-grid {
    grid-template-columns: 1fr;
    gap: 26px;
  }
}

@media (max-width: 700px) {
  .welcome-mark {
    display: none;
  }

  .support-line {
    align-items: flex-start;
    flex-wrap: wrap;
  }

  .support-line p {
    flex-direction: column;
    gap: 2px;
  }

  .support-line button {
    margin-left: 23px;
  }

  .primary-heading {
    grid-template-columns: 24px minmax(0, 1fr);
  }

  .primary-actions {
    align-items: flex-start;
    flex-direction: column;
    margin-left: 34px;
  }

  .recent-note {
    margin-left: 34px;
  }

  .chart-container {
    height: 220px;
  }

  .insight-row {
    flex-direction: column;
    gap: 12px;
  }
}
</style>