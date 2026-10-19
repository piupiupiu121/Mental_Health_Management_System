<script setup lang="ts">
import { computed, onMounted, ref } from "vue";
import { ElMessage } from "element-plus";
import { Bell, Paperclip, Refresh, Search, Switch } from "@element-plus/icons-vue";
import AppStatusBadge from "@/components/common/AppStatusBadge.vue";
import {
  downloadFeedbackAttachment,
  getCounselorOptions,
  getFeedbackDetail,
  getFeedbackStats,
  listStaffFeedbacks,
  markFeedbackProcessed,
  markFeedbackRead,
  replyFeedback,
  transferFeedback,
} from "@/api/feedback";
import type { CounselorOption, FeedbackAttachment, FeedbackDetail, FeedbackStats, FeedbackSummary } from "@/api/feedback";

type StatusTone = "neutral" | "info" | "primary" | "success" | "warning" | "danger";
const loading = ref(false);
const rows = ref<FeedbackSummary[]>([]);
const stats = ref<FeedbackStats>({ total: 0, pending: 0, read: 0, replied: 0, processed: 0, averageOverallScore: 0 });
const counselors = ref<CounselorOption[]>([]);
const detail = ref<FeedbackDetail | null>(null);
const detailOpen = ref(false);
const replyText = ref("");
const replyFiles = ref<File[]>([]);
const replying = ref(false);
const transferOpen = ref(false);
const transferTargetId = ref<number | undefined>();
const transferReason = ref("");
const filters = ref({ status: "", overallScore: undefined as number | undefined, keyword: "", counselorId: undefined as number | undefined });
const dateRange = ref<[string, string] | null>(null);
const role = localStorage.getItem("role") || "counselor";
const isAdmin = computed(() => role === "admin");
const statusText: Record<string, string> = { pending: "待处理", read: "已读", replied: "已回复", processed: "已处理" };
const statusType: Record<string, StatusTone> = { pending: "warning", read: "info", replied: "primary", processed: "success" };

function formatTime(value?: string) { return value ? value.replace("T", " ").slice(0, 16) : "—"; }

async function loadAll() {
  loading.value = true;
  try {
    const params: Record<string, unknown> = {
      status: filters.value.status || undefined,
      overallScore: filters.value.overallScore || undefined,
      keyword: filters.value.keyword || undefined,
      counselorId: filters.value.counselorId || undefined,
      startDate: dateRange.value?.[0],
      endDate: dateRange.value?.[1],
    };
    const [listRes, statsRes] = await Promise.all([listStaffFeedbacks(params), getFeedbackStats()]);
    if (listRes.code === 200) rows.value = listRes.data || [];
    if (statsRes.code === 200 && statsRes.data) stats.value = statsRes.data;
    if (isAdmin.value && counselors.value.length === 0) {
      const counselorRes = await getCounselorOptions();
      if (counselorRes.code === 200) counselors.value = counselorRes.data || [];
    }
  } finally { loading.value = false; }
}

async function openDetail(row: FeedbackSummary) {
  const res = await getFeedbackDetail(row.id);
  if (res.code === 200 && res.data) {
    detail.value = res.data;
    detailOpen.value = true;
    if (row.status === "pending") await handleRead(row.id, false);
  }
}

async function handleRead(id: number, refresh = true) {
  await markFeedbackRead(id);
  if (detail.value?.id === id) detail.value.status = "read";
  if (refresh) { ElMessage.success("已标记为已读"); await loadAll(); }
}
async function handleProcessed(id: number) {
  await markFeedbackProcessed(id);
  ElMessage.success("已标记为已处理");
  await loadAll();
  if (detail.value?.id === id) detail.value.status = "processed";
}

function pickFiles(event: Event) {
  const input = event.target as HTMLInputElement;
  const files = Array.from(input.files || []);
  if (files.length > 5 || files.some((file) => file.size > 10 * 1024 * 1024)) {
    ElMessage.warning("每条消息最多5个附件，单个附件不超过10MB");
    input.value = "";
    return;
  }
  replyFiles.value = files;
  input.value = "";
}

async function sendReply() {
  if (!detail.value?.id) return;
  if (!replyText.value.trim() && replyFiles.value.length === 0) { ElMessage.warning("请输入回复内容或选择附件"); return; }
  replying.value = true;
  try {
    const res = await replyFeedback(detail.value.id, replyText.value.trim(), replyFiles.value);
    if (res.code === 200 && res.data) {
      detail.value = res.data;
      replyText.value = "";
      replyFiles.value = [];
      await loadAll();
    }
  } finally { replying.value = false; }
}

function handleTransfer() {
  if (!detail.value?.id || !isAdmin.value) return;
  transferTargetId.value = undefined;
  transferReason.value = "";
  transferOpen.value = true;
}

async function confirmTransfer() {
  if (!detail.value?.id || !transferTargetId.value) {
    ElMessage.warning("请选择目标疏导师");
    return;
  }
  transferOpen.value = false;
  await transferFeedback(detail.value.id, transferTargetId.value, transferReason.value);
  ElMessage.success("案例已转派");
  detailOpen.value = false;
  await loadAll();
}

async function downloadAttachment(item: FeedbackAttachment) {
  try { await downloadFeedbackAttachment(item); } catch { ElMessage.error("附件下载失败"); }
}

onMounted(loadAll);
</script>

<template>
  <div class="feedback-workbench">
    <div class="page-head">
      <div><h2>案例标注反馈</h2><p>查看用户评分、匿名沟通、标记处理并追踪转派记录</p></div>
      <el-button :icon="Refresh" @click="loadAll">刷新</el-button>
    </div>
    <div v-if="stats.pending > 0" class="feedback-attention">
      <el-icon :size="20"><Bell /></el-icon>
      <div><strong>当前有 {{ stats.pending }} 条待处理反馈</strong><span>优先查看低分反馈和用户补充内容。</span></div>
      <el-button type="warning" round plain @click="filters.status = 'pending'; loadAll()">查看待处理</el-button>
    </div>

    <div class="stat-grid">
      <el-card shadow="never"><span>全部反馈</span><strong>{{ stats.total }}</strong></el-card>
      <el-card shadow="never"><span>待处理</span><strong class="warning">{{ stats.pending }}</strong></el-card>
      <el-card shadow="never"><span>已读</span><strong>{{ stats.read }}</strong></el-card>
      <el-card shadow="never"><span>已回复</span><strong>{{ stats.replied }}</strong></el-card>
      <el-card shadow="never"><span>已处理</span><strong class="success">{{ stats.processed }}</strong></el-card>
      <el-card shadow="never"><span>平均总体评分</span><strong>{{ Number(stats.averageOverallScore || 0).toFixed(1) }}</strong></el-card>
    </div>
    <el-card shadow="never" class="filter-card">
      <el-select v-model="filters.status" clearable placeholder="处理状态" style="width:130px">
        <el-option label="待处理" value="pending" /><el-option label="已读" value="read" />
        <el-option label="已回复" value="replied" /><el-option label="已处理" value="processed" />
      </el-select>
      <el-select v-model="filters.overallScore" clearable placeholder="总体评分" style="width:120px">
        <el-option v-for="n in 5" :key="n" :label="`${n} 星`" :value="n" />
      </el-select>
      <el-date-picker v-model="dateRange" type="daterange" value-format="YYYY-MM-DD" start-placeholder="开始日期" end-placeholder="结束日期" style="width:250px" />
      <el-select v-if="isAdmin" v-model="filters.counselorId" clearable placeholder="疏导师" style="width:160px">
        <el-option v-for="item in counselors" :key="item.id" :label="item.nickname || item.username" :value="item.id" />
      </el-select>
      <el-input v-model="filters.keyword" clearable placeholder="关键词 / 编号 / 案例ID" style="width:220px" @keyup.enter="loadAll" />
      <el-button type="primary" :icon="Search" @click="loadAll">查询</el-button>
    </el-card>
    <el-table v-loading="loading" :data="rows" stripe>
      <el-table-column prop="id" label="反馈ID" width="90" />
      <el-table-column label="来访者" width="130"><template #default="{ row }">{{ isAdmin ? row.userCode : row.anonymousUserLabel || "匿名来访者" }}</template></el-table-column>
      <el-table-column prop="alertId" label="案例ID" width="100" />
      <el-table-column prop="counselorName" label="疏导师" width="120" />
      <el-table-column label="总体评分" width="120"><template #default="{ row }"><el-rate :model-value="row.overallScore" disabled /></template></el-table-column>
      <el-table-column prop="comment" label="文字意见" min-width="180" show-overflow-tooltip />
      <el-table-column label="状态" width="100"><template #default="{ row }"><AppStatusBadge :tone="statusType[row.status] as StatusTone">{{ statusText[row.status] }}</AppStatusBadge></template></el-table-column>
      <el-table-column label="更新时间" width="150"><template #default="{ row }">{{ formatTime(row.updateTime) }}</template></el-table-column>
      <el-table-column label="操作" width="220" fixed="right"><template #default="{ row }">
        <el-button link type="primary" @click="openDetail(row)">查看沟通</el-button>
        <el-button v-if="row.status === 'pending'" link type="warning" @click="handleRead(row.id)">标记已读</el-button>
        <el-button v-if="row.status !== 'processed'" link type="success" @click="handleProcessed(row.id)">标记已处理</el-button>
      </template></el-table-column>
    </el-table>
    <el-dialog v-model="detailOpen" title="案例反馈详情" width="860px">
      <template v-if="detail">
        <div class="detail-head">
          <div><strong>案例 #{{ detail.alertId }}</strong><span>{{ isAdmin ? detail.userCode : detail.anonymousUserLabel }}</span><span>{{ detail.counselorName }}</span></div>
          <div><AppStatusBadge v-if="detail.status" :tone="statusType[detail.status] as StatusTone">{{ statusText[detail.status] }}</AppStatusBadge><el-button v-if="isAdmin" size="small" :icon="Switch" @click="handleTransfer">转派</el-button></div>
        </div>
        <div class="rating-summary"><span>总体 {{ detail.overallScore }}</span><span>响应 {{ detail.responseSpeedScore }}</span><span>专业 {{ detail.professionalismScore }}</span><span>沟通 {{ detail.communicationScore }}</span><span>帮助 {{ detail.helpfulnessScore }}</span></div>
        <p v-if="detail.comment" class="comment-box">{{ detail.comment }}</p>
        <div class="message-list">
          <div v-for="message in detail.messages" :key="message.id" class="message" :class="message.senderRole">
            <div class="message-meta">{{ message.senderName }} · {{ formatTime(message.createTime) }}</div>
            <div class="message-bubble">{{ message.content }}</div>
            <div class="attachment-list"><button v-for="file in message.attachments" :key="file.id" @click="downloadAttachment(file)"><el-icon><Paperclip /></el-icon>{{ file.originalName }}</button></div>
          </div>
        </div>
        <div v-if="!detail.locked" class="reply-box">
          <el-input v-model="replyText" type="textarea" :rows="2" placeholder="回复用户反馈" />
          <div class="reply-actions">
            <label class="file-picker"><el-icon><Paperclip /></el-icon>附件<input type="file" multiple accept=".jpg,.jpeg,.png,.webp,.gif,.pdf,.doc,.docx,.txt" @change="pickFiles" /></label>
            <span v-for="file in replyFiles" :key="file.name" class="file-chip">{{ file.name }}</span>
            <el-button type="primary" :loading="replying" @click="sendReply">发送回复</el-button>
          </div>
        </div>
        <div v-else class="locked-tip">该反馈已锁定，仅可查看。</div>
      </template>
    </el-dialog>

    <el-dialog v-model="transferOpen" title="转派案例" width="460px">
      <el-select v-model="transferTargetId" placeholder="选择新的接警疏导师" style="width:100%">
        <el-option v-for="item in counselors" :key="item.id" :label="item.nickname || item.username" :value="item.id" />
      </el-select>
      <el-input v-model="transferReason" type="textarea" :rows="3" maxlength="500" show-word-limit placeholder="转派原因（选填）" style="margin-top:12px" />
      <template #footer>
        <el-button @click="transferOpen = false">取消</el-button>
        <el-button type="primary" @click="confirmTransfer">确认转派</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.feedback-workbench{max-width:1320px;margin:0 auto}.page-head{display:flex;justify-content:space-between;align-items:center;margin-bottom:16px}.page-head h2{margin:0}.page-head p{margin:6px 0 0;color:#6b7973;font-size: 14px}.stat-grid{display:grid;grid-template-columns:repeat(6,minmax(0,1fr));gap:10px;margin-bottom:14px}.stat-grid :deep(.el-card__body){display:flex;flex-direction:column;gap:6px}.stat-grid span{font-size: 14px;color:#6b7973}.stat-grid strong{font-size: 24px;color:#1f2d2a}.stat-grid .warning{color:#a9773e}.stat-grid .success{color:#4f7f65}.filter-card{margin-bottom:14px}.filter-card :deep(.el-card__body){display:flex;gap:10px;flex-wrap:wrap}.detail-head{display:flex;justify-content:space-between;align-items:center;gap:12px}.detail-head div{display:flex;gap:10px;align-items:center;flex-wrap:wrap}.rating-summary{display:flex;gap:12px;margin:14px 0;color:#4f5f59}.comment-box{background:#f7f4ed;padding:10px;border-radius:8px;white-space:pre-wrap}.message-list{max-height:340px;overflow:auto;margin-top:12px}.message{margin-bottom:12px}.message.user{text-align:left}.message.counselor,.message.admin{text-align:right}.message-meta{font-size: 13px;color:#6b7973}.message-bubble{display:inline-block;text-align:left;background:#f7f4ed;border-radius:10px;padding:8px 12px;max-width:80%;white-space:pre-wrap}.message.user .message-bubble{background:#f7f4ed}.message.counselor .message-bubble,.message.admin .message-bubble{background:#dfeae5}.message.system{text-align:center}.message.system .message-bubble{font-size: 13px;background:#f7f4ed}.attachment-list{display:flex;flex-direction:column;gap:4px;margin-top:5px}.attachment-list button{border:0;background:transparent;color:#2f6b62;text-align:left;cursor:pointer;padding:0}.reply-box{border-top:1px solid #dfe4de;padding-top:12px}.reply-actions{display:flex;gap:8px;align-items:center;flex-wrap:wrap;margin-top:10px}.file-picker{display:inline-flex;gap:5px;align-items:center;border:1px dashed #b7cbc5;color:#2f6b62;border-radius:8px;padding:7px 10px;cursor:pointer}.file-picker input{display:none}.file-chip{background:#f7f4ed;padding:5px 8px;border-radius:6px;font-size: 13px}.locked-tip{text-align:center;color:#6b7973;padding:12px}@media(max-width:1100px){.stat-grid{grid-template-columns:repeat(3,1fr)}}@media(max-width:700px){.stat-grid{grid-template-columns:repeat(2,1fr)}}

.feedback-attention {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 14px;
  padding: 14px 16px;
  border: 1px solid rgba(217, 154, 69, 0.24);
  border-radius: var(--mb-radius-lg);
  color: var(--mb-warning);
  background: #fffbf3;
}

.feedback-attention div { flex: 1; min-width: 0; }
.feedback-attention strong { display: block; color: var(--mb-text); font-size: 14px; }
.feedback-attention span { display: block; margin-top: 4px; color: var(--mb-text-muted); font-size: 13px; }

@media (max-width: 768px) {
  .feedback-attention { align-items: flex-start; flex-wrap: wrap; }
  .feedback-attention .el-button { width: 100%; }
}</style>