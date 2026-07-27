import sys, os
sys.stdout.reconfigure(encoding='utf-8', errors='replace')

vue_path = r'D:\Mental_Health_Management_System\mindbridge-web\src\views\user\TrendsView.vue'
original = open(vue_path, 'rb').read().decode('utf-8')
lines = original.split('\n')

# 1. Update imports
old_import = 'import { fetchTimeline, fetchTrendStats, fetchEmotionTrend, fetchEmotionTags } from \"@/api/trends\";'
new_import = 'import { fetchTimeline, fetchTrendStats, fetchDailyMood, fetchDailyChats, fetchMonthlyEmotionCompare } from \"@/api/trends\";'
lines = [l.replace(import_old, import_new) for l in lines]

# 2. Update data refs
old_refs = '''const trendData = ref<Array<{ date: string; intensity: number }>>([]);
const tagData = ref<Array<{ name: string; value: number }>>([]);'''
new_refs = '''const dailyMoodData = ref<Array<{ date: string; avgIntensity: number }>>([]);
const dailyChatData = ref<Array<{ date: string; count: number }>>([]);
const monthlyCompareData = ref<{ currentMonth: Array<{ type: string; count: number }>; lastMonth: Array<{ type: string; count: number }> } | null>(null);'''
lines = '\n'.join(lines).replace(old_refs, new_refs).split('\n')

# 3. Update chart refs
old_charts = 'let chartLine: echarts.ECharts | null = null;\nlet chartBar: echarts.ECharts | null = null;'
new_charts = 'let chartDualAxis: echarts.ECharts | null = null;\nlet chartGroupBar: echarts.ECharts | null = null;'
lines = '\n'.join(lines).replace(old_charts, new_charts).split('\n')

# 4. Replace loadCharts
old_load = '''async function loadCharts() {
  try {
    const [trendRes, tagRes] = await Promise.all([
      fetchEmotionTrend(days.value),
      fetchEmotionTags(days.value),
    ]);
    if (trendRes.code === 200 && Array.isArray(trendRes.data)) trendData.value = trendRes.data;
    if (tagRes.code === 200 && Array.isArray(tagRes.data)) tagData.value = tagRes.data;
    nextTick(() => initCharts());
  } catch { /* ignore */ }
}'''
new_load = '''async function loadCharts() {
  try {
    const [moodRes, chatRes, compareRes] = await Promise.all([
      fetchDailyMood(days.value),
      fetchDailyChats(days.value),
      fetchMonthlyEmotionCompare(),
    ]);
    if (moodRes.code === 200 && Array.isArray(moodRes.data)) dailyMoodData.value = moodRes.data;
    if (chatRes.code === 200 && Array.isArray(chatRes.data)) dailyChatData.value = chatRes.data;
    if (compareRes.code === 200 && compareRes.data) monthlyCompareData.value = compareRes.data as any;
    nextTick(() => initCharts());
  } catch { /* ignore */ }
}'''
lines = '\n'.join(lines).replace(old_load, new_load).split('\n')

# 5. Replace initCharts
old_init_start = '// ===== ECharts ====='
old_init_end = '// ===== Timeline'

# Find the old init section
idx_start = '\n'.join(lines).find(old_init_start)
idx_end = '\n'.join(lines).find(old_init_end, idx_start)
if idx_start >= 0 and idx_end > idx_start:
    before_init = '\n'.join(lines)[:idx_start]
    after_init = '\n'.join(lines)[idx_end:]
    
    new_init = '''// ===== ECharts =====
const emotionLabels: Record<string, string> = {
  happy: "快乐", sad: "悲伤", anxious: "焦虑", calm: "平静", angry: "愤怒", fear: "恐惧",
};

function initCharts() {
  const dualEl = document.getElementById("chart-dual-axis");
  if (dualEl) {
    if (chartDualAxis) chartDualAxis.dispose();
    chartDualAxis = echarts.init(dualEl);

    // Merge dailyMood and dailyChat by date
    const moodMap = new Map<string, number>();
    dailyMoodData.value.forEach((d) => moodMap.set(d.date, d.avgIntensity));
    const chatMap = new Map<string, number>();
    dailyChatData.value.forEach((d) => chatMap.set(d.date, d.count));

    const allDates = [...new Set([...moodMap.keys(), ...chatMap.keys()])].sort();
    const intensityData = allDates.map((d) => moodMap.get(d) ?? null);
    const chatData = allDates.map((d) => chatMap.get(d) ?? null);

    chartDualAxis.setOption({
      tooltip: {
        trigger: "axis",
        formatter: (params: any[]) => {
          let s = "<b>" + params[0].axisValue + "</b><br/>";
          params.forEach((p: any) => { s += p.marker + " " + p.seriesName + ": " + (p.value ?? "无数据") + "<br/>"; });
          return s;
        },
      },
      legend: { data: ["情绪强度", "AI对话次数"], bottom: 0, icon: "circle", itemWidth: 8, itemHeight: 8 },
      grid: { left: 44, right: 44, top: 12, bottom: 36 },
      xAxis: {
        type: "category", data: allDates.map((d) => d.slice(5)),
        axisLine: { show: false }, axisTick: { show: false },
        axisLabel: { color: "#909399", fontSize: 11 },
      },
      yAxis: [
        {
          type: "value", min: 0, max: 5, name: "情绪强度",
          splitLine: { lineStyle: { color: "#f0f2f5", type: "dashed" } },
          axisLabel: { color: "#7DCEA0", fontSize: 11 },
          nameTextStyle: { color: "#7DCEA0", fontSize: 11 },
        },
        {
          type: "value", min: 0, name: "对话次数",
          splitLine: { show: false },
          axisLabel: { color: "#6C9BCF", fontSize: 11 },
          nameTextStyle: { color: "#6C9BCF", fontSize: 11 },
        },
      ],
      series: [
        {
          name: "情绪强度", type: "line", yAxisIndex: 0,
          smooth: true, symbol: "circle", symbolSize: 6,
          data: intensityData,
          lineStyle: { color: "#7DCEA0", width: 2.5 },
          itemStyle: { color: "#7DCEA0" },
          areaStyle: { color: { type: "linear", x: 0, y: 0, x2: 0, y2: 1, colorStops: [{ offset: 0, color: "rgba(125,206,160,0.25)" }, { offset: 1, color: "rgba(125,206,160,0.02)" }] } },
          connectNulls: true,
        },
        {
          name: "AI对话次数", type: "bar", yAxisIndex: 1,
          data: chatData,
          itemStyle: { color: "#6C9BCF", borderRadius: [3, 3, 0, 0] },
          barMaxWidth: 20,
        },
      ],
    });
  }

  const barEl = document.getElementById("chart-group-bar");
  if (barEl) {
    if (chartGroupBar) chartGroupBar.dispose();
    chartGroupBar = echarts.init(barEl);

    const types = ["happy", "sad", "anxious", "calm", "angry", "fear"];
    const labels = types.map((t) => emotionLabels[t] || t);
    const curData = monthlyCompareData.value?.currentMonth || [];
    const lastData = monthlyCompareData.value?.lastMonth || [];
    const curMap = new Map(curData.map((d) => [d.type, d.count]));
    const lastMap = new Map(lastData.map((d) => [d.type, d.count]));

    const curCounts = types.map((t) => curMap.get(t) ?? 0);
    const lastCounts = types.map((t) => lastMap.get(t) ?? 0);

    chartGroupBar.setOption({
      tooltip: { trigger: "axis" },
      legend: { data: ["本月", "上月"], bottom: 0, icon: "roundRect", itemWidth: 12, itemHeight: 8 },
      grid: { left: 36, right: 16, top: 12, bottom: 36 },
      xAxis: {
        type: "category", data: labels,
        axisLine: { show: false }, axisTick: { show: false },
        axisLabel: { color: "#303133", fontSize: 12, fontWeight: 500 },
      },
      yAxis: {
        type: "value", min: 0,
        splitLine: { lineStyle: { color: "#f0f2f5", type: "dashed" } },
        axisLabel: { color: "#909399", fontSize: 11 },
      },
      series: [
        {
          name: "本月", type: "bar",
          data: curCounts,
          itemStyle: { color: "#6C9BCF", borderRadius: [4, 4, 0, 0] },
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
}'''
    
    full = before_init + new_init + after_init
    lines = full.split('\n')

result = '\n'.join(lines)

# 6. Update template section - replace chart card titles and IDs
result = result.replace('<div class="chart-title">情绪强度趋势</div>', '<div class="chart-title">情绪强度与求助频率</div>')
result = result.replace('<div class="chart-title">情绪标签统计</div>', '<div class="chart-title">情绪类型月度对比</div>')
result = result.replace('id="trend-line-chart"', 'id="chart-dual-axis"')
result = result.replace('id="trend-bar-chart"', 'id="chart-group-bar"')

# 7. Update fallback empty-text
result = result.replace('暂无情绪趋势数据', '暂无情绪数据，快去打卡吧')
result = result.replace('暂无标签数据', '暂无对比数据，下月再来看看')

open(vue_path, 'wb').write(result.encode('utf-8'))
print('TrendsView.vue updated successfully!')
