<script setup lang="ts">
import AppFilterBar from "@/components/common/AppFilterBar.vue";
import AppPageHeader from "@/components/common/AppPageHeader.vue";
import AppTableCard from "@/components/common/AppTableCard.vue";
import AppEmptyState from "@/components/common/AppEmptyState.vue";
import AppStatusBadge from "@/components/common/AppStatusBadge.vue";
import { computed, onMounted, reactive, ref } from "vue";
import { ElMessage } from "element-plus";
import { Refresh, Search, View, Pointer, CircleCheck, CircleClose } from "@element-plus/icons-vue";
import {
  assignAdminAlert,
  closeAdminAlert,
  getAdminAlertDetail,
  getAdminAlertStats,
  getAdminAlerts,
  getAdminCounselors,
  ignoreAdminAlert,
} from "@/api/admin";
import type { AdminAlert, AdminAlertDetail, AdminAlertStats, AdminUser } from "@/api/admin";
import { issueTypeLabel } from "@/utils/issueType";
import { riskIntentLabel } from "@/utils/riskIntent";

const loading = ref(false);
const rows = ref<AdminAlert[]>([]);
const total = ref(0);
const page = ref(1);
const size = ref(20);
const counselors = ref<AdminUser[]>([]);
const dateRange = ref<[string, string] | null>(null);
const filters = reactive({ riskLevel: "", status: "", counselorId: undefined as number | undefined, keyword: "" });
const stats = ref<AdminAlertStats>({ total: 0, pending: 0, processing: 0, closed: 0, ignored: 0, highRiskPending: 0 });
const detailOpen = ref(false);
const detail = ref<AdminAlertDetail | null>(null);
const assignOpen = ref(false);
const assignTargetId = ref<number | undefined>();
const assignReason = ref("");
const currentAlert = ref<AdminAlert | null>(null);
const resolveOpen = ref(false);
const resolveMode = ref<"close" | "ignore">("close");
const resolveReason = ref("");

const statCards = computed(() => [
  { label: "预警总数", value: stats.value.total, color: "#4f89c4" },
  { label: "待处理", value: stats.value.pending, color: "#e18b42" },
  { label: "高风险未闭环", value: stats.value.highRiskPending, color: "#e05252" },
  { label: "处理中", value: stats.value.processing, color: "#8a6bc0" },
  { label: "已结案", value: stats.value.closed, color: "#53a66f" },
  { label: "已忽略", value: stats.value.ignored, color: "#8795a5" },
]);
type StatusTone = "neutral" | "info" | "primary" | "success" | "warning" | "danger";
const riskConfig: Record<string, { label: string; type: StatusTone; color: string }> = {
  high: { label: "高风险", type: "danger", color: "#e05252" },
  medium: { label: "中风险", type: "warning", color: "#e18b42" },
  low: { label: "低风险", type: "info", color: "#2f6b62" },
};
const statusConfig: Record<string, { label: string; type: StatusTone }> = {
  pending: { label: "待处理", type: "warning" },
  processing: { label: "处理中", type: "primary" },
  closed: { label: "已结案", type: "success" },
  ignored: { label: "已忽略", type: "info" },
};
function formatTime(value?: string) { return value ? value.replace("T", " ").slice(0, 16) : "—"; }
async function loadData() {
  loading.value = true;
  try {
    const [listRes, statsRes] = await Promise.all([
      getAdminAlerts({ ...filters, startDate: dateRange.value?.[0], endDate: dateRange.value?.[1], page: page.value, size: size.value }),
      getAdminAlertStats(),
    ]);
    if (listRes.code === 200 && listRes.data) { rows.value = listRes.data.records; total.value = listRes.data.total; }
    if (statsRes.code === 200 && statsRes.data) stats.value = statsRes.data;
  } finally { loading.value = false; }
}
async function loadCounselors() { const res = await getAdminCounselors({ status: 1, page: 1, size: 100 }); if (res.code === 200 && res.data) counselors.value = res.data.records; }
function search() { page.value = 1; loadData(); }
function resetFilters() { filters.riskLevel = ""; filters.status = ""; filters.counselorId = undefined; filters.keyword = ""; dateRange.value = null; search(); }
function handleSizeChange(value: number) { size.value = value; page.value = 1; loadData(); }
async function openDetail(row: AdminAlert) { const res = await getAdminAlertDetail(row.id); if (res.code === 200 && res.data) { detail.value = res.data; detailOpen.value = true; } }
function openAssign(row: AdminAlert) { currentAlert.value = row; assignTargetId.value = undefined; assignReason.value = ""; assignOpen.value = true; }
async function submitAssign() {
  if (!currentAlert.value || !assignTargetId.value) { ElMessage.warning("请选择目标疏导师"); return; }
  await assignAdminAlert(currentAlert.value.id, assignTargetId.value, assignReason.value);
  ElMessage.success(currentAlert.value.counselorId ? "案例已转派" : "案例已指派"); assignOpen.value = false; loadData();
}
function openResolve(row: AdminAlert, mode: "close" | "ignore") { currentAlert.value = row; resolveMode.value = mode; resolveReason.value = ""; resolveOpen.value = true; }
async function submitResolve() {
  if (!currentAlert.value || !resolveReason.value.trim()) { ElMessage.warning("请填写处理原因"); return; }
  if (resolveMode.value === "close") await closeAdminAlert(currentAlert.value.id, resolveReason.value.trim());
  else await ignoreAdminAlert(currentAlert.value.id, resolveReason.value.trim());
  ElMessage.success(resolveMode.value === "close" ? "案例已结案" : "预警已忽略"); resolveOpen.value = false; loadData();
}
onMounted(() => { loadCounselors(); loadData(); });
</script><template>
  <div class="page">
    <AppPageHeader title="预警监管" subtitle="全局查看风险预警，进行案例指派、转派、结案与忽略。"><template #actions><el-button :icon="Refresh" :loading="loading" @click="loadData">刷新</el-button></template></AppPageHeader>
    <section class="stat-grid"><el-card v-for="item in statCards" :key="item.label" shadow="never" class="stat-card"><span>{{ item.label }}</span><strong :style="{ color: item.color }">{{ item.value }}</strong></el-card></section>
    <AppFilterBar>
      <div class="filters">
        <el-input v-model="filters.keyword" clearable placeholder="案例ID / U编号 / 风险内容" style="width:230px" @keyup.enter="search" />
        <el-select v-model="filters.riskLevel" clearable placeholder="风险等级" style="width:130px"><el-option label="高风险" value="high" /><el-option label="中风险" value="medium" /><el-option label="低风险" value="low" /></el-select>
        <el-select v-model="filters.status" clearable placeholder="处理状态" style="width:130px"><el-option label="待处理" value="pending" /><el-option label="处理中" value="processing" /><el-option label="已结案" value="closed" /><el-option label="已忽略" value="ignored" /></el-select>
        <el-select v-model="filters.counselorId" clearable placeholder="负责疏导师" style="width:160px"><el-option v-for="item in counselors" :key="item.id" :label="item.nickname || item.username" :value="item.id" /></el-select>
        <el-date-picker v-model="dateRange" type="daterange" value-format="YYYY-MM-DD" start-placeholder="开始日期" end-placeholder="结束日期" style="width:245px" />
        <el-button type="primary" :icon="Search" @click="search">查询</el-button><el-button @click="resetFilters">重置</el-button>
      </div>
    </AppFilterBar>    <AppTableCard title="预警列表" description="优先处理高风险与长时间未闭环的预警案例。" :count="total">
      <el-table v-loading="loading" :data="rows" stripe>
        <el-table-column prop="id" label="案例ID" width="90" />
        <el-table-column prop="userCode" label="来访者" width="110"><template #default="{ row }"><span class="user-code">{{ row.userCode }}</span></template></el-table-column>
        <el-table-column label="风险" width="90"><template #default="{ row }"><AppStatusBadge :tone="riskConfig[row.riskLevel]?.type">{{ riskConfig[row.riskLevel]?.label }}</AppStatusBadge></template></el-table-column>
        <el-table-column label="风险意图" width="120"><template #default="{ row }">{{ riskIntentLabel(row.intentCode) }}</template></el-table-column>
        <el-table-column label="问题领域" width="110"><template #default="{ row }">{{ issueTypeLabel(row.issueType) }}</template></el-table-column>
        <el-table-column label="状态" width="100"><template #default="{ row }"><AppStatusBadge :tone="statusConfig[row.status]?.type">{{ statusConfig[row.status]?.label }}</AppStatusBadge></template></el-table-column>
        <el-table-column prop="triggerContent" label="触发摘要" min-width="260" show-overflow-tooltip />
        <el-table-column prop="counselorName" label="负责疏导师" width="120"><template #default="{ row }">{{ row.counselorName || "未分配" }}</template></el-table-column>
        <el-table-column label="跟进/未读" width="110" align="center"><template #default="{ row }">{{ row.followUpCount }} / {{ row.unreadCount }}</template></el-table-column>
        <el-table-column label="创建时间" width="160"><template #default="{ row }">{{ formatTime(row.createTime) }}</template></el-table-column>
        <el-table-column label="操作" width="250" fixed="right"><template #default="{ row }"><el-button link type="primary" :icon="View" @click="openDetail(row)">详情</el-button><el-button v-if="row.status === 'pending' || row.status === 'processing'" link type="warning" :icon="Pointer" @click="openAssign(row)">{{ row.counselorId ? "转派" : "指派" }}</el-button><el-button v-if="row.status === 'pending' || row.status === 'processing'" link type="success" :icon="CircleCheck" @click="openResolve(row, 'close')">结案</el-button><el-button v-if="row.status === 'pending' || row.status === 'processing'" link type="info" :icon="CircleClose" @click="openResolve(row, 'ignore')">忽略</el-button></template></el-table-column>
        <template #empty><AppEmptyState compact title="暂无预警数据" description="调整风险等级、处理状态或时间范围后再查看。" /></template>
      </el-table>
      <div class="pager"><el-pagination v-model:current-page="page" :page-size="size" :total="total" layout="total, sizes, prev, pager, next" @current-change="loadData" @size-change="handleSizeChange" /></div>
    </AppTableCard>    <el-dialog v-model="detailOpen" title="预警详情" width="780px">
      <template v-if="detail">
        <div class="detail-grid">
          <div><span>案例ID</span><strong>{{ detail.id }}</strong></div><div><span>来访者</span><strong>{{ detail.userCode }}</strong></div>
          <div><span>风险等级</span><strong>{{ riskConfig[detail.riskLevel]?.label }}</strong></div><div><span>风险意图</span><strong>{{ riskIntentLabel(detail.intentCode) }}</strong></div><div><span>问题领域</span><strong>{{ issueTypeLabel(detail.issueType) }}</strong></div>
          <div><span>当前状态</span><strong>{{ statusConfig[detail.status]?.label }}</strong></div><div><span>分类来源</span><strong>{{ detail.classificationSource === "ai" ? `AI${detail.issueConfidence != null ? ` · ${(detail.issueConfidence * 100).toFixed(0)}%` : ""}` : "规则兜底" }}</strong></div>
          <div><span>负责疏导师</span><strong>{{ detail.counselorName || "未分配" }}</strong></div><div><span>沟通消息</span><strong>{{ detail.communicationCount }} 条 / 未读 {{ detail.unreadCount }}</strong></div>
          <div><span>创建时间</span><strong>{{ formatTime(detail.createTime) }}</strong></div><div><span>处理时间</span><strong>{{ formatTime(detail.handledAt) }}</strong></div>
        </div>
        <div class="info-block"><span>风险关键词</span><p>{{ detail.riskKeywords || "—" }}</p></div>
        <div class="info-block"><span>触发内容</span><p>{{ detail.triggerContent || "—" }}</p></div>
        <div class="info-block"><span>判定依据</span><p>{{ detail.judgeBasis || "—" }}</p></div>
        <h4>处理时间线</h4>
        <el-timeline v-if="detail.timeline.length"><el-timeline-item v-for="item in detail.timeline" :key="`${item.type}-${item.id}`" :timestamp="formatTime(item.createTime)" placement="top"><div class="timeline-head"><strong>{{ item.title }}</strong><span>{{ item.operatorName }}</span></div><p>{{ item.content || "—" }}</p></el-timeline-item></el-timeline>
        <el-empty v-else description="暂无处理记录" :image-size="64" />
      </template>
      <template #footer><el-button @click="detailOpen = false">关闭</el-button></template>
    </el-dialog>
    <el-dialog v-model="assignOpen" :title="currentAlert?.counselorId ? '转派案例' : '指派案例'" width="480px">
      <el-select v-model="assignTargetId" placeholder="选择目标疏导师" style="width:100%"><el-option v-for="item in counselors" :key="item.id" :label="`${item.nickname || item.username}（承接 ${item.assignedAlertCount}）`" :value="item.id" /></el-select>
      <el-input v-model="assignReason" type="textarea" :rows="3" maxlength="500" show-word-limit placeholder="指派或转派原因（选填）" style="margin-top:12px" />
      <template #footer><el-button @click="assignOpen = false">取消</el-button><el-button type="primary" @click="submitAssign">确认</el-button></template>
    </el-dialog>
    <el-dialog v-model="resolveOpen" :title="resolveMode === 'close' ? '案例结案' : '忽略预警'" width="480px">
      <el-alert :title="resolveMode === 'close' ? '结案后案例状态将不可继续跟进。' : '忽略表示该预警经人工判断无需继续处理。'" type="warning" :closable="false" />
      <el-input v-model="resolveReason" type="textarea" :rows="4" maxlength="500" show-word-limit placeholder="请填写处理原因" style="margin-top:14px" />
      <template #footer><el-button @click="resolveOpen = false">取消</el-button><el-button :type="resolveMode === 'close' ? 'success' : 'info'" @click="submitResolve">确认{{ resolveMode === 'close' ? '结案' : '忽略' }}</el-button></template>
    </el-dialog>
  </div>
</template><style scoped>
.page{max-width:1440px;margin:0 auto}.page-head{display:flex;justify-content:space-between;align-items:flex-end;margin-bottom:15px}.page-head h2{margin:0}.filters{display:flex;gap:10px;flex-wrap:wrap}.pager{display:flex;justify-content:flex-end;padding-top:14px}
.stat-grid{display:grid;grid-template-columns:repeat(6,1fr);gap:12px;margin-bottom:14px}.stat-card :deep(.el-card__body){padding:15px}.stat-card span{display:block;color:#8292a4;font-size: 13px}.stat-card strong{display:block;margin-top:5px;font-size: 25px}.filter-card{margin-bottom:14px}.filter-card :deep(.el-card__body){padding:14px}
.table-card :deep(.el-card__body){padding:6px 14px 14px}.user-code{color:#4f89c4;font-family:Consolas,monospace;font-weight:700}.detail-grid{display:grid;grid-template-columns:repeat(2,1fr);gap:10px}.detail-grid div,.info-block{padding:10px 12px;border-radius:9px;background:#f7fafc}.detail-grid span,.info-block span{display:block;color:#91a0af;font-size: 13px}.detail-grid strong{display:block;margin-top:4px;color:#1f2d2a}
.info-block{margin-top:10px}.info-block p{margin:5px 0 0;color:#4a5c70;line-height:1.6;white-space:pre-wrap}.timeline-head{display:flex;justify-content:space-between;color:#1f2d2a}.timeline-head span{color:#8b99a8;font-size: 13px}@media(max-width:1180px){.stat-grid{grid-template-columns:repeat(3,1fr)}}@media(max-width:700px){.stat-grid{grid-template-columns:repeat(2,1fr)}.page-head{flex-direction:column;align-items:flex-start;gap:10px}.detail-grid{grid-template-columns:1fr}}
</style>
