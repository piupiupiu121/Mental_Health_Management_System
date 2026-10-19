<script setup lang="ts">
import AppPageHeader from "@/components/common/AppPageHeader.vue";
import { computed, onMounted, ref } from "vue";
import { ElMessage } from "element-plus";
import { Download, Refresh } from "@element-plus/icons-vue";
import { downloadAdminReport, getAdminReportSummary } from "@/api/admin";
import type { AdminDashboard } from "@/api/admin";

const days = ref(30);
const loading = ref(false);
const exporting = ref("");
const summary = ref<AdminDashboard | null>(null);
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
    const res = await getAdminReportSummary(days.value);
    if (res.code === 200 && res.data) summary.value = res.data;
  } finally { loading.value = false; }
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
    <section class="report-grid"><el-card v-for="item in reports" :key="item.type" shadow="never" class="report-card"><div><h3>{{ item.title }}</h3><p>{{ item.desc }}</p></div><el-button type="primary" :icon="Download" :loading="exporting === item.type" @click="exportReport(item.type)">导出 CSV</el-button></el-card></section>
  </div>
</template>
<style scoped>
.page{max-width:1440px;margin:0 auto}.page-head{display:flex;justify-content:space-between;align-items:flex-end;margin-bottom:15px}.page-head h2{margin:0}.actions{display:flex;gap:10px}.stat-grid{display:grid;grid-template-columns:repeat(6,1fr);gap:12px;margin-bottom:18px}.stat-grid :deep(.el-card__body){padding:16px}.stat-grid span{display:block;color:#6b7973;font-size: 13px}.stat-grid strong{display:block;margin-top:6px;color:#1f2d2a;font-size: 26px}.report-grid{display:grid;grid-template-columns:repeat(2,1fr);gap:14px}.report-card :deep(.el-card__body){display:flex;align-items:center;justify-content:space-between;gap:20px;padding:22px}.report-card h3{margin:0;color:#1f2d2a}.report-card p{margin:7px 0 0;color:#8d9cab;font-size: 14px}@media(max-width:1180px){.stat-grid{grid-template-columns:repeat(3,1fr)}}@media(max-width:760px){.stat-grid,.report-grid{grid-template-columns:1fr}.page-head{flex-direction:column;align-items:flex-start;gap:10px}}
</style>