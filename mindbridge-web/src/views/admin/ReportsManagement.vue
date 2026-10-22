<script setup lang="ts">
import AppPageHeader from "@/components/common/AppPageHeader.vue";
import { computed, onMounted, ref } from "vue";
import { ElMessage } from "element-plus";
import { Download, Refresh, Search } from "@element-plus/icons-vue";
import {
  downloadAdminReport,
  getAdminAlertQualityStats,
  getAdminReportSummary,
  getAdminShadowEvaluation,
} from "@/api/admin";
import type { AdminAlertQualityStats, AdminDashboard, AdminShadowEvaluation } from "@/api/admin";
import { RISK_INTENT_OPTIONS, riskIntentLabel } from "@/utils/riskIntent";

const days = ref(30);
const loading = ref(false);
const exporting = ref("");
const summary = ref<AdminDashboard | null>(null);
const qualityStats = ref<AdminAlertQualityStats | null>(null);
const shadowEvaluation = ref<AdminShadowEvaluation | null>(null);
const shadowLoading = ref(false);
const shadowIntentFilter = ref("");
const shadowModelFilter = ref("");
const shadowPromptFilter = ref("");
const shadowPage = ref(1);
const shadowSize = ref(8);
const riskLevelLabel = (value: string) => ({ high: "高风险", medium: "中风险", low: "低风险", none: "无风险" }[value] || value);
const shadowDecisionLabel = (value?: string) => ({ alert: "建议预警", watch: "观察", ignore: "不预警" }[value || ""] || value || "—");
const shadowCards = computed(() => {
  const e = shadowEvaluation.value;
  return [
    { label: "影子样本", value: e?.totalAssessments || 0 },
    { label: "影子建议预警", value: e?.shadowAlertSuggested || 0 },
    { label: "仅影子发现", value: e?.shadowOnlySuggested || 0 },
    { label: "意图匹配率", value: `${(e?.intentMatchRate || 0).toFixed(1)}%` },
    { label: "等级匹配率", value: `${(e?.riskLevelMatchRate || 0).toFixed(1)}%` },
    { label: "人工纠错样本", value: e?.correctedSamples || 0 },
  ];
});
const qualityCards = computed(() => {
  const q = qualityStats.value;
  return [
    { label: "反馈覆盖率", value: `${(q?.feedbackCoverage || 0).toFixed(1)}%` },
    { label: "有效确认率", value: `${(q?.confirmedRate || 0).toFixed(1)}%` },
    { label: "误报率", value: `${(q?.falsePositiveRate || 0).toFixed(1)}%` },
    { label: "纠错意图数", value: q?.correctedIntentCount || 0 },
    { label: "影子评估数", value: q?.shadowAssessmentCount || 0 },
    { label: "影子告警建议", value: q?.shadowAlertSuggestedCount || 0 },
  ];
});
const cards = computed(() => {
  const o = summary.value?.overview;
  return [
    { label: "来访者用户", value: o?.totalUsers || 0 },
    { label: "疏导师", value: o?.totalCounselors || 0 },
    { label: "预警案例", value: o?.totalAlerts || 0 },
    { label: "已结案", value: o?.closedAlerts || 0 },
    { label: "服务反馈", value: o?.totalFeedbacks || 0 },
    { label: "平均评分", value: o?.totalFeedbacks ? o.averageOverallScore.toFixed(1) : "—" },
  ];
});const reports = [
  { type: "users" as const, title: "账号数据报表", desc: "导出用户账号、角色、状态和联系方式。" },
  { type: "alerts" as const, title: "预警案例报表", desc: "导出风险等级、处理状态和接警疏导师。" },
  { type: "feedback" as const, title: "案例反馈报表", desc: "导出五维评分、反馈状态和提交时间。" },
  { type: "workload" as const, title: "疏导师工作量报表", desc: "导出承接量、结案量和平均服务评分。" },
];
async function loadData() {
  loading.value = true;
  try {
    const [summaryRes, qualityRes] = await Promise.all([
      getAdminReportSummary(days.value),
      getAdminAlertQualityStats(days.value),
    ]);
    if (summaryRes.code === 200 && summaryRes.data) summary.value = summaryRes.data;
    if (qualityRes.code === 200 && qualityRes.data) qualityStats.value = qualityRes.data;
    await loadShadowEvaluation();
  } finally { loading.value = false; }
}
async function loadShadowEvaluation() {
  shadowLoading.value = true;
  try {
    const res = await getAdminShadowEvaluation({
      days: days.value,
      riskIntent: shadowIntentFilter.value || undefined,
      modelName: shadowModelFilter.value.trim() || undefined,
      promptVersion: shadowPromptFilter.value.trim() || undefined,
      page: shadowPage.value,
      size: shadowSize.value,
    });
    if (res.code === 200 && res.data) shadowEvaluation.value = res.data;
  } finally { shadowLoading.value = false; }
}
function applyShadowFilters() {
  shadowPage.value = 1;
  void loadShadowEvaluation();
}
function handleShadowPage(page: number) {
  shadowPage.value = page;
  void loadShadowEvaluation();
}
async function exportReport(type: "users" | "alerts" | "feedback" | "workload") {
  exporting.value = type;
  try { await downloadAdminReport(type, days.value); ElMessage.success("报表已开始下载"); }
  catch { ElMessage.error("报表导出失败"); }
  finally { exporting.value = ""; }
}
onMounted(loadData);
</script><template>
  <div v-loading="loading" class="page">
    <AppPageHeader title="运营报表" subtitle="按时间范围汇总平台数据，并导出 CSV 报表。"><template #actions><el-radio-group v-model="days" @change="loadData"><el-radio-button :label="7">近 7 天</el-radio-button><el-radio-button :label="30">近 30 天</el-radio-button><el-radio-button :label="90">近 90 天</el-radio-button></el-radio-group><el-button :icon="Refresh" @click="loadData">刷新</el-button></template></AppPageHeader>
    <section class="stat-grid"><el-card v-for="item in cards" :key="item.label" shadow="never"><span>{{ item.label }}</span><strong>{{ item.value }}</strong></el-card></section>
    <section class="quality-panel">
      <div class="quality-panel-head"><div><h2>预警质量与纠错</h2><p>结合疏导师确认、误报和纠错标注，观察风险意图识别质量。</p></div><span>近 {{ days }} 天</span></div>
      <div class="quality-card-grid"><el-card v-for="item in qualityCards" :key="item.label" shadow="never"><span>{{ item.label }}</span><strong>{{ item.value }}</strong></el-card></div>
      <div class="distribution-grid">
        <el-card shadow="never" class="distribution-card"><h3>修正风险意图分布</h3><div v-if="qualityStats?.correctedIntentDistribution?.length" class="distribution-list"><div v-for="item in qualityStats.correctedIntentDistribution" :key="item.key" class="distribution-row"><span>{{ riskIntentLabel(item.key) }}</span><strong>{{ item.count }}</strong></div></div><p v-else>暂无纠错意图数据</p></el-card>
        <el-card shadow="never" class="distribution-card"><h3>修正风险等级分布</h3><div v-if="qualityStats?.correctedRiskLevelDistribution?.length" class="distribution-list"><div v-for="item in qualityStats.correctedRiskLevelDistribution" :key="item.key" class="distribution-row"><span>{{ riskLevelLabel(item.key) }}</span><strong>{{ item.count }}</strong></div></div><p v-else>暂无纠错等级数据</p></el-card>
      </div>
    </section>
    <section v-loading="shadowLoading" class="shadow-panel">
      <div class="shadow-panel-head">
        <div><h2>影子模式评估</h2><p>对比大模型影子建议与规则实际执行结果，并查看人工纠错后的意图与等级匹配情况。</p></div>
        <div class="shadow-filters">
          <el-select v-model="shadowIntentFilter" clearable size="small" placeholder="全部意图" style="width: 150px">
            <el-option v-for="option in RISK_INTENT_OPTIONS" :key="option.value" :label="option.label" :value="option.value" />
          </el-select>
          <el-input v-model="shadowModelFilter" clearable size="small" placeholder="模型名称" style="width: 150px" />
          <el-input v-model="shadowPromptFilter" clearable size="small" placeholder="Prompt 版本" style="width: 140px" />
          <el-button size="small" type="primary" :icon="Search" @click="applyShadowFilters">查询</el-button>
        </div>
      </div>
      <div class="quality-card-grid"><el-card v-for="item in shadowCards" :key="item.label" shadow="never"><span>{{ item.label }}</span><strong>{{ item.value }}</strong></el-card></div>
      <div class="shadow-breakdown-grid">
        <el-card shadow="never" class="distribution-card">
          <h3>按模型 / Prompt 版本</h3>
          <el-table :data="shadowEvaluation?.modelBreakdown || []" size="small" empty-text="暂无影子数据">
            <el-table-column label="模型" min-width="140"><template #default="{ row }">{{ row.modelName || "未记录" }}</template></el-table-column>
            <el-table-column label="Prompt" width="120"><template #default="{ row }">{{ row.promptVersion || "未记录" }}</template></el-table-column>
            <el-table-column prop="total" label="样本" width="70" />
            <el-table-column prop="shadowAlertSuggested" label="建议预警" width="90" />
            <el-table-column prop="shadowOnlySuggested" label="仅影子发现" width="100" />
            <el-table-column label="意图匹配率" width="105"><template #default="{ row }">{{ (row.intentMatchRate || 0).toFixed(1) }}%</template></el-table-column>
          </el-table>
        </el-card>
        <el-card shadow="never" class="distribution-card">
          <h3>按风险意图</h3>
          <el-table :data="shadowEvaluation?.intentBreakdown || []" size="small" empty-text="暂无影子数据">
            <el-table-column label="风险意图" min-width="140"><template #default="{ row }">{{ riskIntentLabel(row.riskIntent) }}</template></el-table-column>
            <el-table-column prop="total" label="样本" width="70" />
            <el-table-column prop="shadowAlertSuggested" label="建议预警" width="90" />
            <el-table-column prop="shadowOnlySuggested" label="仅影子发现" width="100" />
            <el-table-column label="意图匹配率" width="105"><template #default="{ row }">{{ (row.intentMatchRate || 0).toFixed(1) }}%</template></el-table-column>
          </el-table>
        </el-card>
      </div>
      <el-card shadow="never" class="shadow-samples">
        <div class="shadow-samples-head"><h3>最近影子样本</h3><span>共 {{ shadowEvaluation?.page.total || 0 }} 条</span></div>
        <el-table :data="shadowEvaluation?.page.records || []" size="small" empty-text="暂无影子模式样本">
          <el-table-column label="时间" width="155"><template #default="{ row }">{{ row.createTime ? row.createTime.replace("T", " ") : "—" }}</template></el-table-column>
          <el-table-column label="来访者" width="95"><template #default="{ row }">{{ row.userCode }}</template></el-table-column>
          <el-table-column label="影子意图 / 等级" min-width="170"><template #default="{ row }"><strong>{{ riskIntentLabel(row.shadowRiskIntent) }}</strong><br /><span class="muted">{{ riskLevelLabel(row.shadowRiskLevel || "none") }}</span></template></el-table-column>
          <el-table-column label="实际 / 影子动作" width="145"><template #default="{ row }"><span>{{ shadowDecisionLabel(row.decision) }}</span><br /><span class="muted">{{ shadowDecisionLabel(row.shadowDecision) }}</span></template></el-table-column>
          <el-table-column label="人工纠正" min-width="150"><template #default="{ row }"><span>{{ row.correctedIntent ? riskIntentLabel(row.correctedIntent) : "—" }}</span><br /><span class="muted">{{ row.correctedRiskLevel ? riskLevelLabel(row.correctedRiskLevel) : "—" }}</span></template></el-table-column>
          <el-table-column label="匹配" width="110"><template #default="{ row }"><span v-if="row.intentMatched == null && row.riskLevelMatched == null" class="muted">—</span><span v-else>意图{{ row.intentMatched ? "✓" : "✗" }} / 等级{{ row.riskLevelMatched ? "✓" : "✗" }}</span></template></el-table-column>
          <el-table-column label="证据摘要" min-width="180" show-overflow-tooltip><template #default="{ row }">{{ row.evidenceRedacted || row.shadowReasonSummary || "—" }}</template></el-table-column>
        </el-table>
        <div class="shadow-pagination"><el-pagination background small layout="prev, pager, next" :page-size="shadowSize" :total="shadowEvaluation?.page.total || 0" :current-page="shadowPage" @current-change="handleShadowPage" /></div>
      </el-card>
    </section>
    <section class="report-grid"><el-card v-for="item in reports" :key="item.type" shadow="never" class="report-card"><div><h3>{{ item.title }}</h3><p>{{ item.desc }}</p></div><el-button type="primary" :icon="Download" :loading="exporting === item.type" @click="exportReport(item.type)">导出 CSV</el-button></el-card></section>
  </div>
</template>
<style scoped>
.page{max-width:1440px;margin:0 auto}.page-head{display:flex;justify-content:space-between;align-items:flex-end;margin-bottom:15px}.page-head h2{margin:0}.actions{display:flex;gap:10px}.stat-grid{display:grid;grid-template-columns:repeat(6,1fr);gap:12px;margin-bottom:18px}.stat-grid :deep(.el-card__body){padding:16px}.stat-grid span{display:block;color:#6b7973;font-size: 13px}.stat-grid strong{display:block;margin-top:6px;color:#1f2d2a;font-size: 26px}.report-grid{display:grid;grid-template-columns:repeat(2,1fr);gap:14px}.report-card :deep(.el-card__body){display:flex;align-items:center;justify-content:space-between;gap:20px;padding:22px}.report-card h3{margin:0;color:#1f2d2a}.report-card p{margin:7px 0 0;color:#8d9cab;font-size: 14px}.quality-panel{margin:4px 0 18px;padding:18px;border:1px solid #e4ebe8;border-radius:14px;background:#fbfdfc}.quality-panel-head{display:flex;align-items:flex-start;justify-content:space-between;gap:16px;margin-bottom:14px}.quality-panel-head h2{margin:0;color:#1f2d2a;font-size:18px}.quality-panel-head p{margin:6px 0 0;color:#8d9cab;font-size:13px}.quality-panel-head>span{color:#6b7973;font-size:13px}.quality-card-grid{display:grid;grid-template-columns:repeat(4,1fr);gap:12px}.quality-card-grid :deep(.el-card__body){padding:14px}.quality-card-grid span{display:block;color:#6b7973;font-size:13px}.quality-card-grid strong{display:block;margin-top:6px;color:#1f2d2a;font-size:24px}.distribution-grid{display:grid;grid-template-columns:repeat(2,1fr);gap:12px;margin-top:12px}.distribution-card :deep(.el-card__body){padding:14px}.distribution-card h3{margin:0 0 10px;color:#1f2d2a;font-size:14px}.distribution-card p{margin:0;color:#8d9cab;font-size:13px}.distribution-list{display:flex;flex-direction:column;gap:7px}.distribution-row{display:flex;justify-content:space-between;color:#52635d;font-size:13px}.distribution-row strong{color:#1f2d2a}.shadow-panel{margin:4px 0 18px;padding:18px;border:1px solid #e4ebe8;border-radius:14px;background:#f8fbfa}.shadow-panel-head{display:flex;align-items:flex-start;justify-content:space-between;gap:16px;margin-bottom:14px}.shadow-panel-head h2{margin:0;color:#1f2d2a;font-size:18px}.shadow-panel-head p{margin:6px 0 0;color:#8d9cab;font-size:13px}.shadow-filters{display:flex;align-items:center;gap:8px;flex-wrap:wrap;justify-content:flex-end}.shadow-breakdown-grid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:12px;margin-top:12px}.shadow-samples{margin-top:12px}.shadow-samples-head{display:flex;align-items:center;justify-content:space-between;margin-bottom:10px}.shadow-samples-head h3{margin:0;color:#1f2d2a;font-size:14px}.shadow-samples-head span{color:#8d9cab;font-size:13px}.muted{color:#8d9cab;font-size:12px}.shadow-pagination{display:flex;justify-content:flex-end;margin-top:12px}.shadow-panel :deep(.el-card__body){padding:14px}.shadow-panel .quality-card-grid{margin-bottom:2px}@media(max-width:1180px){.stat-grid{grid-template-columns:repeat(3,1fr)}.quality-card-grid{grid-template-columns:repeat(2,1fr)}.shadow-breakdown-grid{grid-template-columns:1fr}.shadow-panel-head{flex-direction:column}.shadow-filters{justify-content:flex-start}}@media(max-width:760px){.stat-grid,.report-grid,.quality-card-grid,.distribution-grid,.shadow-breakdown-grid{grid-template-columns:1fr}.page-head{flex-direction:column;align-items:flex-start;gap:10px}.quality-panel-head{flex-direction:column}.shadow-filters{width:100%}.shadow-filters :deep(.el-select),.shadow-filters :deep(.el-input){width:100%!important}}
</style>
