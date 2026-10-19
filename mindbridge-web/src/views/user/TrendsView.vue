<script setup lang="ts">
import { ref, onMounted, onUnmounted, nextTick, computed, watch } from "vue";
import { useRouter } from "vue-router";
import {
  EditPen, Document, ChatDotRound, Clock, Search, Sunny,
} from "@element-plus/icons-vue";
import { ElMessage } from "element-plus";
import * as echarts from "echarts";
import { fetchTimeline, fetchTrendStats, fetchDailyMood, fetchDailyChats, fetchMonthlyEmotionCompare } from "@/api/trends";
import type { TimelineItem, TimelineParams, TrendStats } from "@/api/trends";

const router = useRouter();

// =====      =====
const days = ref(30);
const typeFilter = ref<string>("all");
const items = ref<TimelineItem[]>([]);
const stats = ref<TrendStats | null>(null);
const dailyMoodData = ref<Array<{ date: string; avgIntensity: number }>>([]);
const dailyChatData = ref<Array<{ date: string; count: number }>>([]);
const monthlyCompareData = ref<{ currentMonth: Array<{ type: string; count: number }>; lastMonth: Array<{ type: string; count: number }> } | null>(null);
const loading = ref(false);
const isInitialLoading = ref(true);
const expandedId = ref<string>("");

// =====      =====
let chartDualAxis: echarts.ECharts | null = null;
let chartGroupBar: echarts.ECharts | null = null;

const dayOptions = [
  { value: 7, label: "近 7 天" },
  { value: 30, label: "近 30 天" },
  { value: 90, label: "近 3 个月" },
];
const typeOptions = [
  { value: "all", label: "全部", icon: Clock },
  { value: "emotion", label: "情绪打卡", icon: EditPen },
  { value: "assessment", label: "心理测评", icon: Document },
  { value: "chat", label: "AI 对话", icon: ChatDotRound },
] as const;

function getTypeInfo(type: string) {
  const map: Record<string, { icon: string; color: string; bg: string }> = {
    emotion_checkin: { icon: "EditPen", color: "#4f7f65", bg: "rgba(79, 127, 101,0.10)" },
    assessment: { icon: "Document", color: "#2f6b62", bg: "rgba(47, 107, 98,0.10)" },
    chat_session: { icon: "ChatDotRound", color: "#c67a52", bg: "rgba(198, 122, 82,0.10)" },
  };
  return map[type] || { icon: "Clock", color: "#6b7973", bg: "rgba(144,147,153,0.10)" };
}

// =====      =====
async function loadTimeline() {
  try {
    const params: TimelineParams = { days: days.value, type: typeFilter.value as TimelineParams["type"] };
    const res = await fetchTimeline(params);
    items.value = (res.code === 200 && res.data) ? (res.data as TimelineItem[]).slice() : [];
  } catch (e: unknown) {
    const msg = e instanceof Error ? e.message : "";
    if (msg) ElMessage.warning(msg);
    items.value = [];
  }
}

async function loadStats() {
  try {
    const res = await fetchTrendStats(days.value, typeFilter.value);
    if (res.code === 200 && res.data) stats.value = res.data;
  } catch { /* ignore */ }
}

async function loadCharts() {
  try {
    const [moodRes, chatRes, compareRes] = await Promise.all([
      fetchDailyMood(days.value),
      fetchDailyChats(days.value),
      fetchMonthlyEmotionCompare(),
    ]);
    if (moodRes.code === 200 && Array.isArray(moodRes.data)) dailyMoodData.value = moodRes.data;
    if (chatRes.code === 200 && Array.isArray(chatRes.data)) dailyChatData.value = chatRes.data;
    if (compareRes.code === 200 && compareRes.data) monthlyCompareData.value = compareRes.data as { currentMonth: Array<{ type: string; count: number }>; lastMonth: Array<{ type: string; count: number }> };
    nextTick(() => initCharts());
  } catch { /* ignore */ }
}

async function loadAll() {
  if (loading.value) return;
  loading.value = true;
  await Promise.all([loadTimeline(), loadStats(), loadCharts()]);
  loading.value = false;
  isInitialLoading.value = false;
}

watch([days, typeFilter], () => { loadAll(); });

// =====      =====
function toggleDetail(id: string) {
  expandedId.value = expandedId.value === id ? "" : id;
}

function goToDetail(item: TimelineItem) {
  if (item.type === "chat_session" && item.detail?.id)
    router.push({ path: "/user/chat", query: { sessionId: item.detail.id as number } });
  else if (item.type === "assessment" && item.detail?.id)
    router.push("/user/assessment/result/" + item.detail.id);
  else if (item.type === "emotion_checkin")
    router.push("/user/checkin");
}

// ===== ECharts =====
function initCharts() {
  const dualEl = document.getElementById("chart-dual-axis");
  if (dualEl) {
    if (chartDualAxis) chartDualAxis.dispose();
    chartDualAxis = echarts.init(dualEl);

    const moodMap = new Map<string, number>();
    dailyMoodData.value.forEach((d) => moodMap.set(d.date, d.avgIntensity));
    const chatMap = new Map<string, number>();
    dailyChatData.value.forEach((d) => chatMap.set(d.date, d.count));

    const allDates = [...new Set([...moodMap.keys(), ...chatMap.keys()])].sort();
    const intensityData = allDates.map((d) => moodMap.get(d) ?? null);
    const chatCountData = allDates.map((d) => chatMap.get(d) ?? null);

    chartDualAxis.setOption({
      tooltip: { trigger: "axis", formatter: function(params: Array<{ axisValue: string; marker: string; seriesName: string; value?: number | null }>) { let s = "<b>" + params[0].axisValue + "</b><br/>"; params.forEach(function(p) { s += p.marker + " " + p.seriesName + ": " + (p.value ?? "无数据") + "<br/>"; }); return s; } },
      legend: { data: ["情绪强度", "AI对话次数"], bottom: 0, icon: "circle", itemWidth: 8, itemHeight: 8 },
      grid: { left: 44, right: 44, top: 12, bottom: 36 },
      xAxis: {
        type: "category", data: allDates.map((d) => d.slice(5)),
        axisLine: { show: false }, axisTick: { show: false },
        axisLabel: { color: "#6b7973", fontSize: 11 },
      },
      yAxis: [
        {
          type: "value", min: 0, max: 5, name: "情绪强度",
          splitLine: { lineStyle: { color: "#e7ebe6", type: "dashed" } },
          axisLabel: { color: "#4f7f65", fontSize: 11 },
          nameTextStyle: { color: "#4f7f65", fontSize: 11 },
        },
        {
          type: "value", min: 0, name: "对话次数",
          splitLine: { show: false },
          axisLabel: { color: "#2f6b62", fontSize: 11 },
          nameTextStyle: { color: "#2f6b62", fontSize: 11 },
        },
      ],
      series: [
        {
          name: "情绪强度", type: "line", yAxisIndex: 0,
          smooth: true, symbol: "circle", symbolSize: 6,
          data: intensityData,
          lineStyle: { color: "#4f7f65", width: 2.5 },
          itemStyle: { color: "#4f7f65" },
          connectNulls: true,
        },
        {
          name: "AI对话次数", type: "bar", yAxisIndex: 1,
          data: chatCountData,
          itemStyle: { color: "#2f6b62", borderRadius: [3, 3, 0, 0] },
          barMaxWidth: 20,
        },
      ],
    });
  }

  const barEl = document.getElementById("chart-group-bar");
  if (barEl) {
    if (chartGroupBar) chartGroupBar.dispose();
    chartGroupBar = echarts.init(barEl);

    const types = ["happy", "calm", "sad", "anxious", "angry", "tired"];
    const labels = types.map(function(t) {
      const labelMap: Record<string, string> = { happy: "快乐", calm: "平静", sad: "难过", anxious: "焦虑", angry: "生气", tired: "疲惫" };
      return labelMap[t] || t;
    });
    const curData = monthlyCompareData.value?.currentMonth || [];
    const lastData = monthlyCompareData.value?.lastMonth || [];
    const curMap = new Map(curData.map(function(d) { return [d.type, d.count]; }));
    const lastMap = new Map(lastData.map(function(d) { return [d.type, d.count]; }));

    const curCounts = types.map(function(t) { return curMap.get(t) ?? 0; });
    const lastCounts = types.map(function(t) { return lastMap.get(t) ?? 0; });

    chartGroupBar.setOption({
      tooltip: { trigger: "axis" },
      legend: { data: ["本月", "上月"], bottom: 0, icon: "roundRect", itemWidth: 12, itemHeight: 8 },
      grid: { left: 36, right: 16, top: 12, bottom: 36 },
      xAxis: {
        type: "category", data: labels,
        axisLine: { show: false }, axisTick: { show: false },
        axisLabel: { color: "#1f2d2a", fontSize: 12, fontWeight: 500 },
      },
      yAxis: {
        type: "value", min: 0,
        splitLine: { lineStyle: { color: "#e7ebe6", type: "dashed" } },
        axisLabel: { color: "#6b7973", fontSize: 11 },
      },
      series: [
        {
          name: "本月", type: "bar",
          data: curCounts,
          itemStyle: { color: "#2f6b62", borderRadius: [4, 4, 0, 0] },
          barMaxWidth: 24, barGap: "20%",
        },
        {
          name: "上月", type: "bar",
          data: lastCounts,
          itemStyle: { color: "#E8E8E8", borderRadius: [4, 4, 0, 0] },
          barMaxWidth: 24,
        },
      ],
    });
  }
}

function handleResize() {
  chartDualAxis?.resize();
  chartGroupBar?.resize();
}

onMounted(() => { loadAll(); window.addEventListener("resize", handleResize); });
onUnmounted(() => {
  window.removeEventListener("resize", handleResize);
  chartDualAxis?.dispose();
  chartGroupBar?.dispose();
});

// =====      =====
const groupedItems = computed(() => {
  const groups: Record<string, TimelineItem[]> = {};
  for (const item of items.value) {
    if (!groups[item.date]) groups[item.date] = [];
    groups[item.date].push(item);
  }
  return Object.entries(groups).sort((a, b) => b[0].localeCompare(a[0]));
});
</script>
<template>
  <div class="trends-page">
    <!--    -->
    <div class="page-header">
      <h1 class="page-title">历史趋势</h1>
      <p class="page-desc">查看您的情感变化记录、心理评估与 AI 对话历史</p>
    </div>

    <!--     -->
    <div class="filter-bar">
      <div class="filter-group">
        <span class="filter-label">时间范围</span>
        <el-select v-model="days" size="small" class="filter-select">
          <el-option v-for="opt in dayOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
        </el-select>
      </div>
      <div class="filter-group">
        <span class="filter-label">数据类型</span>
        <div class="type-tabs">
          <button v-for="opt in typeOptions" :key="opt.value"
            :class="['type-tab', { active: typeFilter === opt.value }]" @click="typeFilter = opt.value">
            <el-icon :size="14"><component :is="opt.icon" /></el-icon>{{ opt.label }}
          </button>
        </div>
      </div>
    </div>

    <!--     -->
    <div v-if="isInitialLoading" class="loading-state">
      <el-icon class="loading-icon" :size="36" color="#2f6b62"><Clock /></el-icon>
      <p>正在加载数据...</p>
    </div>

    <template v-else>
      <!-- =====       ===== -->
      <section class="stats-row">
        <div class="stat-card">
          <div class="stat-icon" style="background:#4f7f65;color:#fff;">
            <el-icon :size="20"><EditPen /></el-icon>
          </div>
          <div class="stat-body">
            <span class="stat-value">{{ stats?.checkinCount ?? 0 }}</span>
            <span class="stat-label">情感打卡</span>
          </div>
        </div>
        <div class="stat-card">
          <div class="stat-icon" style="background:#2f6b62;color:#fff;">
            <el-icon :size="20"><Document /></el-icon>
          </div>
          <div class="stat-body">
            <span class="stat-value">{{ stats?.assessmentCount ?? 0 }}</span>
            <span class="stat-label">心理评估</span>
          </div>
        </div>
        <div class="stat-card">
          <div class="stat-icon" style="background:#c67a52;color:#fff;">
            <el-icon :size="20"><ChatDotRound /></el-icon>
          </div>
          <div class="stat-body">
            <span class="stat-value">{{ stats?.sessionCount ?? 0 }}</span>
            <span class="stat-label">AI 对话</span>
          </div>
        </div>
        <div class="stat-card">
          <div class="stat-icon" style="background:#a9773e;color:#fff;">
            <el-icon :size="20"><Sunny /></el-icon>
          </div>
          <div class="stat-body">
            <span class="stat-value">{{ (stats?.avgIntensity ?? 0).toFixed(1) }}</span>
            <span class="stat-label">平均强度 /5</span>
          </div>
        </div>
      </section>

      <!-- =====     ===== -->
      <section class="charts-row">
        <div class="chart-card">
          <h3 class="chart-title">情绪强度与求助频率</h3>
          <div v-if="dailyMoodData.length === 0 && dailyChatData.length === 0" class="chart-empty">暂无情绪数据，快去打卡吧</div>
          <div v-else id="chart-dual-axis" class="chart-container" />
        </div>
        <div class="chart-card">
          <h3 class="chart-title">情绪类型月度对比</h3>
          <div v-if="!monthlyCompareData" class="chart-empty">暂无对比数据，下月再来看看</div>
          <div v-else id="chart-group-bar" class="chart-container" />
        </div>
      </section>

      <!-- =====     ===== -->
      <section class="timeline-section">
        <h3 class="section-title">时间线</h3>

        <div v-if="items.length === 0" class="empty-state">
          <el-icon :size="48" color="#8a9691"><Search /></el-icon>
          <h3 class="empty-title">暂无活动记录</h3>
          <p class="empty-text">开始使用情感打卡、心理评估或与 AI 对话<br/>您的活动记录将在这里自动呈现</p>
        </div>

        <div v-else class="timeline-container">
          <div v-for="[date, group] in groupedItems" :key="date" class="timeline-group">
            <div class="date-header">
              <div class="date-line" /><span class="date-label">{{ date }}</span><div class="date-line" />
            </div>
            <div class="timeline-items">
              <div v-for="(item, idx) in group" :key="item.type + '-' + (item.detail?.id || idx)" class="timeline-item">
                <div class="timeline-dot-wrapper">
                  <div class="timeline-dot" :style="{ background: getTypeInfo(item.type).color }">
                    <el-icon :size="14" color="#fff"><component :is="getTypeInfo(item.type).icon" /></el-icon>
                  </div>
                  <div v-if="idx < group.length - 1" class="timeline-line" />
                </div>
                <div class="timeline-card" @click="toggleDetail(item.type + '-' + (item.detail?.id || idx))">
                  <div class="card-header">
                    <span class="card-time"><el-icon :size="12"><Clock /></el-icon> {{ item.time }}</span>
                    <el-tag v-for="tag in (item.tags || []).slice(0, 3)" :key="tag" size="small"
                      :style="{ background: getTypeInfo(item.type).bg, color: getTypeInfo(item.type).color, borderColor: 'transparent' }">
                      {{ tag }}
                    </el-tag>
                  </div>
                  <h4 class="card-title">{{ item.title }}</h4>
                  <p class="card-summary">{{ item.summary }}</p>
                  <Transition name="expand">
                    <div v-if="expandedId === item.type + '-' + (item.detail?.id || idx)" class="card-detail">
                      <div v-if="item.type === 'emotion_checkin'" class="detail-content">
                        <p>   {{ item.detail?.intensity || 0 }}/5   {{ item.detail?.emotionType || '' }}</p>
                        <p v-if="item.detail?.diaryText" class="diary-text">{{ item.detail?.diaryText as string }}</p>
                      </div>
                      <div v-if="item.type === 'assessment'" class="detail-content">
                        <p>得分 {{ item.detail?.totalScore || 0 }} 分</p>
                        <p v-if="item.detail?.interpretation" class="interpretation-text">
                          {{ (item.detail?.interpretation as string).substring(0, 120) }}
                        </p>
                        <el-button size="small" round @click.stop="goToDetail(item)">查看详细报告</el-button>
                      </div>
                      <div v-if="item.type === 'chat_session'" class="detail-content">
                        <p>{{ item.detail?.messageCount || 0 }} 条消息</p>
                        <el-button size="small" round @click.stop="goToDetail(item)">继续对话</el-button>
                      </div>
                    </div>
                  </Transition>
                </div>
              </div>
            </div>
          </div>
          <div class="load-more end-text">
            <div class="end-line" /><span>共 {{ items.length }} 条</span><div class="end-line" />
          </div>
        </div>
      </section>
    </template>
  </div>
</template>
<style scoped>
.trends-page { max-width: 900px; margin: 0 auto; padding-bottom: 40px; }

.page-header { margin-bottom: 20px; }
.page-title { font-size: 26px; font-weight: 700; color: var(--mb-text); margin: 0 0 6px; }
.page-desc { font-size: 15px; color: var(--mb-text-muted); margin: 0; }

/*     */
.filter-bar {
  display: flex; align-items: center; gap: 16px; flex-wrap: wrap; margin-bottom: 20px;
  padding: 12px 16px; background: #fff; border-radius: 10px; box-shadow: 0 2px 8px rgba(47, 107, 98,0.06);
}
.filter-group { display: flex; align-items: center; gap: 8px; }
.filter-label { font-size: 14px; color: var(--mb-text-secondary); white-space: nowrap; font-weight: 500; }
.filter-select { width: 110px; }
.type-tabs { display: flex; gap: 4px; background: var(--mb-bg); border-radius: 8px; padding: 3px; }
.type-tab {
  display: flex; align-items: center; gap: 4px; padding: 5px 10px; border: none; border-radius: 6px;
  font-size: 14px; color: var(--mb-text-secondary); background: transparent; cursor: pointer; transition: all 0.2s; white-space: nowrap;
}
.type-tab:hover { color: #2f6b62; }
.type-tab.active { color: #fff; background: #2f6b62; box-shadow: 0 2px 6px rgba(47, 107, 98,0.3); }

/*      */
.loading-state {
  display: flex; flex-direction: column; align-items: center; justify-content: center;
  padding: 80px 20px; color: var(--mb-text-muted); gap: 14px;
}
.loading-icon { animation: spin 2s linear infinite; }
@keyframes spin { from { transform: rotate(0deg); } to { transform: rotate(360deg); } }

/*      */
.stats-row { display: grid; grid-template-columns: repeat(4, 1fr); gap: 14px; margin-bottom: 20px; }
.stat-card {
  display: flex; align-items: center; gap: 14px; background: #fff; border-radius: 12px;
  padding: 18px 16px; box-shadow: 0 2px 8px rgba(47, 107, 98,0.06);
}
.stat-icon {
  width: 44px; height: 44px; display: flex; align-items: center; justify-content: center;
  border-radius: 12px; flex-shrink: 0;
}
.stat-body { display: flex; flex-direction: column; }
.stat-value { font-size: 24px; font-weight: 700; color: var(--mb-text); line-height: 1.2; }
.stat-label { font-size: 13px; color: var(--mb-text-muted); margin-top: 2px; }

/*     */
.charts-row { display: grid; grid-template-columns: 1fr 1fr; gap: 16px; margin-bottom: 24px; }
.chart-card {
  background: #fff; border-radius: 12px; padding: 16px; box-shadow: 0 2px 8px rgba(47, 107, 98,0.06);
}
.chart-title { font-size: 14px; font-weight: 600; color: var(--mb-text); margin: 0 0 10px; }
.chart-container { width: 100%; height: 200px; }
.chart-empty {
  display: flex; align-items: center; justify-content: center; height: 200px;
  font-size: 14px; color: #8a9691;
}

/*     */
.timeline-section { margin-top: 4px; }
.section-title { font-size: 16px; font-weight: 600; color: var(--mb-text); margin: 0 0 14px; }

/*     */
.empty-state {
  text-align: center; padding: 40px 20px; background: #fff; border-radius: 12px;
  box-shadow: 0 2px 8px rgba(47, 107, 98,0.06);
}
.empty-title { font-size: 18px; font-weight: 600; color: var(--mb-text); margin: 12px 0 6px; }
.empty-text { font-size: 14px; color: var(--mb-text-muted); line-height: 1.8; margin: 0; }

/*     */
.timeline-group { margin-bottom: 6px; }
.date-header { display: flex; align-items: center; gap: 10px; margin-bottom: 12px; }
.date-line { flex: 1; height: 1px; background: var(--mb-border); }
.date-label { font-size: 14px; font-weight: 600; color: var(--mb-text-secondary); white-space: nowrap; }
.timeline-items { position: relative; padding-left: 30px; }
.timeline-item { display: flex; gap: 14px; margin-bottom: 2px; }
.timeline-dot-wrapper {
  display: flex; flex-direction: column; align-items: center;
  width: 30px; margin-left: -30px; flex-shrink: 0;
}
.timeline-dot {
  width: 30px; height: 30px; border-radius: 50%; display: flex; align-items: center;
  justify-content: center; box-shadow: 0 2px 6px rgba(0,0,0,0.08); z-index: 1; flex-shrink: 0;
}
.timeline-line { width: 2px; flex: 1; min-height: 14px; background: var(--mb-border); }
.timeline-card {
  flex: 1; background: #fff; border-radius: 10px; padding: 12px 14px; margin-bottom: 10px;
  box-shadow: 0 2px 8px rgba(47, 107, 98,0.04); cursor: pointer;
  transition: all 0.25s ease; border: 1px solid #e7ebe6;
}
.timeline-card:hover { box-shadow: 0 4px 16px rgba(47, 107, 98,0.10); transform: translateX(2px); }
.card-header { display: flex; align-items: center; gap: 6px; margin-bottom: 6px; }
.card-time { display: flex; align-items: center; gap: 3px; font-size: 13px; color: var(--mb-text-muted); margin-right: auto; }
.card-title { font-size: 14px; font-weight: 600; color: var(--mb-text); margin: 0 0 3px; }
.card-summary { font-size: 14px; color: var(--mb-text-muted); margin: 0; line-height: 1.5; }
.card-detail { margin-top: 10px; padding-top: 10px; border-top: 1px solid #e7ebe6; }
.detail-content { display: flex; flex-direction: column; gap: 8px; }
.diary-text {
  font-size: 14px; color: var(--mb-text-secondary); line-height: 1.7; margin: 0;
  background: #fffdf9; padding: 10px; border-radius: 8px;
}
.interpretation-text { font-size: 14px; color: var(--mb-text-secondary); line-height: 1.6; margin: 0; }

/*      */
.expand-enter-active, .expand-leave-active { transition: all 0.25s ease; overflow: hidden; }
.expand-enter-from, .expand-leave-to { opacity: 0; max-height: 0; margin-top: 0; padding-top: 0; }
.expand-enter-to, .expand-leave-from { opacity: 1; max-height: 400px; }

/*    */
.load-more { display: flex; align-items: center; justify-content: center; gap: 10px; padding: 16px 0; }
.end-text { display: flex; align-items: center; gap: 10px; color: var(--mb-text-muted); font-size: 14px; }
.end-line { width: 60px; height: 1px; background: #dfe4de; }

/*     */
@media (max-width: 768px) {
  .stats-row { grid-template-columns: repeat(2, 1fr); }
  .charts-row { grid-template-columns: 1fr; }
  .filter-bar { flex-direction: column; align-items: stretch; gap: 8px; }
  .filter-group { flex-direction: column; align-items: flex-start; gap: 3px; }
  .filter-select { width: 100%; }
  .type-tabs { width: 100%; overflow-x: auto; }
}
@media (max-width: 400px) {
  .stats-row { grid-template-columns: 1fr 1fr; gap: 10px; }
  .stat-card { padding: 12px 10px; }
  .stat-value { font-size: 20px; }
  .page-title { font-size: 22px; }
}

/* Final visual pass */
.trends-page { max-width: 1180px; }
.page-header { padding-bottom: 18px; border-bottom: 1px solid var(--mb-border); }
.page-title { font-size: 24px; font-weight: 650; letter-spacing: -0.3px; }
.filter-bar { padding: 10px 12px; border: 1px solid var(--mb-border); border-radius: 8px; background: var(--mb-card); box-shadow: none; }
.type-tabs { border-radius: 6px; background: var(--mb-surface-muted); }
.type-tab { border-radius: 5px; }
.type-tab.active { box-shadow: none; }
.stats-row { gap: 12px; }
.stat-card { padding: 16px 14px; border: 1px solid var(--mb-border); border-radius: 10px; background: var(--mb-card); box-shadow: none; }
.stat-icon { width: 36px; height: 36px; border-radius: 8px; }
.stat-value { font-size: 22px; font-weight: 650; }
.charts-row { gap: 12px; }
.chart-card { padding: 18px; border: 1px solid var(--mb-border); border-radius: 10px; background: var(--mb-card); box-shadow: none; }
.empty-state { border: 1px solid var(--mb-border); border-radius: 10px; background: var(--mb-card); box-shadow: none; }
.timeline-dot { box-shadow: none; }
.timeline-card { border: 1px solid var(--mb-border); border-radius: 8px; background: var(--mb-card); box-shadow: none; }
.timeline-card:hover { transform: none; box-shadow: none; border-color: var(--mb-border-strong); background: #fdfbf6; }
.diary-text { border: 1px solid var(--mb-border); border-radius: 6px; background: var(--mb-surface-muted); }
</style>
