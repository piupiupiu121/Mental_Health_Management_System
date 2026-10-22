<script setup lang="ts">
import { ref, computed, onMounted, onUnmounted } from "vue";
import { useRouter } from "vue-router";
import {
  View,
  ChatDotRound,
  Document,
  EditPen,
  CircleCheck,
  Promotion,
  Bell,
  Refresh,
} from "@element-plus/icons-vue";
import { ElMessage, ElMessageBox, ElNotification } from "element-plus";
import {
  getMyCases,
  getFollowUpRecords,
  addFollowUp,
  completeReturnVisit,
  escalateAlert,
  closeCase,
} from "@/api/followup";
import type { FollowUpCase, FollowUpRecord } from "@/api/followup";
import CommunicationDrawer from "@/components/communication/CommunicationDrawer.vue";
import CounselorTransferDialog from "@/components/counselor/CounselorTransferDialog.vue";

const router = useRouter();

// ===== 数据 =====
const loading = ref(false);
const cases = ref<FollowUpCase[]>([]);
const activeTab = ref("all");
const POLL_INTERVAL = 30000;
let pollTimer: ReturnType<typeof setInterval> | null = null;
const notifiedDue = ref<Set<number>>(new Set());

// ===== 对话框状态 =====
const drawerAlertId = ref<number | null>(null);
const drawerPeerName = ref("");
const drawerVisible = ref(false);

const followUpDialog = ref(false);
const followUpCase = ref<FollowUpCase | null>(null);
const followUpForm = ref({ content: "", enableRemind: false, remindAt: "" as string | null });

const returnDialog = ref(false);
const returnContent = ref("");

const escalateDialog = ref(false);
const escalateForm = ref({ escalationType: "HOTLINE" as "HOSPITAL" | "HOTLINE", resource: "", reason: "" });
const counselorTransferVisible = ref(false);
const counselorTransferAlertId = ref<number>();
const counselorTransferUserCode = ref("");

const closeDialog = ref(false);
const closeContent = ref("");

const recordsDialog = ref(false);
const recordsLoading = ref(false);
const records = ref<FollowUpRecord[]>([]);

// ===== 配置 =====
type StatusTone = "neutral" | "info" | "primary" | "success" | "warning" | "danger";
const riskConfig: Record<string, { label: string; tag: StatusTone }> = {
  high: { label: "高风险", tag: "danger" },
  medium: { label: "中风险", tag: "warning" },
  low: { label: "低风险", tag: "info" },
};

const actionConfig: Record<string, { label: string; tag: StatusTone }> = {
  FOLLOW_UP: { label: "跟进记录", tag: "primary" },
  RETURN_VISIT: { label: "回访", tag: "success" },
  ESCALATION: { label: "转介升级", tag: "danger" },
  CLOSE: { label: "结案", tag: "info" },
  IGNORE: { label: "平台忽略", tag: "info" },
};

const tabs = [
  { key: "all", label: "全部" },
  { key: "processing", label: "跟进中" },
  { key: "due", label: "待回访 / 已逾期" },
  { key: "closed", label: "已结案" },
];

// ===== 派生 =====
const filteredCases = computed(() => {
  if (activeTab.value === "processing") return cases.value.filter((c) => c.status === "processing");
  if (activeTab.value === "due") return cases.value.filter((c) => c.status === "processing" && c.remindDue);
  if (activeTab.value === "closed") return cases.value.filter((c) => c.status === "closed");
  return cases.value;
});

const summary = computed(() => ({
  processing: cases.value.filter((c) => c.status === "processing").length,
  due: cases.value.filter((c) => c.status === "processing" && c.remindDue).length,
  closed: cases.value.filter((c) => c.status === "closed").length,
  unread: cases.value.reduce((sum, c) => sum + (c.unreadUserMessages || 0), 0),
}));

// ===== 数据加载 =====
async function loadCases(notify = false) {
  try {
    const res = await getMyCases();
    if (res.code === 200 && Array.isArray(res.data)) {
      const list = res.data;
      if (notify) {
        const newlyDue = list.filter((c) => c.remindDue && !notifiedDue.value.has(c.alertId));
        for (const c of newlyDue) {
          ElNotification({
            title: "回访提醒",
            message: `案例 ${c.userCode} 已到回访时间，请及时跟进。`,
            type: "warning",
            duration: 8000,
          });
        }
      }
      notifiedDue.value = new Set(list.filter((c) => c.remindDue).map((c) => c.alertId));
      cases.value = list;
    }
  } catch {
    // 拦截器已提示
  } finally {
    loading.value = false;
  }
}

function formatTime(value?: string): string {
  if (!value) return "—";
  return value.replace("T", " ").slice(0, 16);
}

// ===== 操作 =====
function viewSession(row: FollowUpCase) {
  router.push(`/counselor/session/${row.alertId}`);
}

function openChat(row: FollowUpCase) {
  drawerAlertId.value = row.alertId;
  drawerPeerName.value = row.userCode;
  drawerVisible.value = true;
}

async function openRecords(row: FollowUpCase) {
  recordsDialog.value = true;
  recordsLoading.value = true;
  records.value = [];
  try {
    const res = await getFollowUpRecords(row.alertId);
    if (res.code === 200 && Array.isArray(res.data)) {
      records.value = res.data;
    }
  } catch {
    // 拦截器已提示
  } finally {
    recordsLoading.value = false;
  }
}

function openFollowUp(row: FollowUpCase) {
  followUpCase.value = row;
  followUpForm.value = { content: "", enableRemind: false, remindAt: null };
  followUpDialog.value = true;
}

async function submitFollowUp() {
  const content = followUpForm.value.content.trim();
  if (!content) {
    ElMessage.warning("请填写跟进内容");
    return;
  }
  if (followUpForm.value.enableRemind && !followUpForm.value.remindAt) {
    ElMessage.warning("请选择回访提醒时间");
    return;
  }
  if (!followUpCase.value) return;
  const res = await addFollowUp(followUpCase.value.alertId, {
    content,
    remindAt: followUpForm.value.enableRemind ? (followUpForm.value.remindAt as string) : undefined,
  });
  if (res.code === 200) {
    ElMessage.success("跟进记录已保存");
    followUpDialog.value = false;
    loadCases();
  }
}

function openReturnVisit(row: FollowUpCase) {
  followUpCase.value = row;
  returnContent.value = "";
  returnDialog.value = true;
}

async function submitReturnVisit() {
  const content = returnContent.value.trim();
  if (!content) {
    ElMessage.warning("请填写本次回访情况");
    return;
  }
  if (!followUpCase.value) return;
  const res = await completeReturnVisit(followUpCase.value.alertId, { content });
  if (res.code === 200) {
    ElMessage.success("回访已完成");
    returnDialog.value = false;
    loadCases();
  }
}

function openEscalate(row: FollowUpCase) {
  followUpCase.value = row;
  escalateForm.value = { escalationType: "HOTLINE", resource: "全国心理援助热线 400-161-9995", reason: "" };
  escalateDialog.value = true;
}

function openCounselorTransfer(row: FollowUpCase) {
  counselorTransferAlertId.value = row.alertId;
  counselorTransferUserCode.value = row.userCode;
  counselorTransferVisible.value = true;
}

async function submitEscalate() {
  const { escalationType, resource, reason } = escalateForm.value;
  if (!resource.trim()) {
    ElMessage.warning("请填写转介资源");
    return;
  }
  if (!reason.trim()) {
    ElMessage.warning("请填写转介原因");
    return;
  }
  if (!followUpCase.value) return;
  const res = await escalateAlert(followUpCase.value.alertId, {
    escalationType,
    resource: resource.trim(),
    reason: reason.trim(),
  });
  if (res.code === 200) {
    ElMessage.success("转介升级已记录，并已推送消息给来访者");
    escalateDialog.value = false;
    loadCases();
  }
}

function openClose(row: FollowUpCase) {
  followUpCase.value = row;
  closeContent.value = "";
  closeDialog.value = true;
}

async function submitClose() {
  const content = closeContent.value.trim();
  if (!content) {
    ElMessage.warning("请填写结案记录");
    return;
  }
  if (!followUpCase.value) return;
  try {
    await ElMessageBox.confirm("结案后将不再出现在跟进列表中，确认结案？", "结案确认", {
      confirmButtonText: "确认结案",
      cancelButtonText: "取消",
      type: "warning",
    });
  } catch {
    return;
  }
  const res = await closeCase(followUpCase.value.alertId, { content });
  if (res.code === 200) {
    ElMessage.success("已结案");
    closeDialog.value = false;
    loadCases();
  }
}

onMounted(() => {
  loadCases(true);
  pollTimer = setInterval(() => loadCases(true), POLL_INTERVAL);
});

onUnmounted(() => {
  if (pollTimer) clearInterval(pollTimer);
});
</script>

<template>
  <div class="followup-page">
    <div class="page-header">
      <div>
        <h2 class="page-title">人工跟进</h2>
        <p class="page-subtitle">已接警案例的处理闭环：跟进、回访、转介升级与结案</p>
      </div>
      <el-button :icon="Refresh" @click="loadCases()">刷新</el-button>
    </div>

    <div v-if="summary.due > 0 || summary.unread > 0" class="followup-attention">
      <el-icon :size="20"><Bell /></el-icon>
      <div>
        <strong>当前有 {{ summary.due }} 个回访待办，{{ summary.unread }} 条新回复</strong>
        <span>建议先处理已逾期回访，再回复来访者消息。</span>
      </div>
      <el-button type="warning" round plain @click="activeTab = 'due'">查看待办</el-button>
    </div>

    <!-- 统计 -->
    <div class="stat-grid">
      <div class="stat-card">
        <div class="stat-label">跟进中</div>
        <div class="stat-value">{{ summary.processing }}</div>
      </div>
      <div class="stat-card warn">
        <div class="stat-label">待回访 / 已逾期</div>
        <div class="stat-value">{{ summary.due }}</div>
      </div>
      <div class="stat-card ok">
        <div class="stat-label">已结案</div>
        <div class="stat-value">{{ summary.closed }}</div>
      </div>
      <div class="stat-card unread">
        <div class="stat-label">新回复</div>
        <div class="stat-value">{{ summary.unread }}</div>
      </div>
    </div>

    <!-- 标签页 -->
    <div class="tab-bar">
      <button
        v-for="tab in tabs"
        :key="tab.key"
        class="tab-btn"
        :class="{ active: activeTab === tab.key }"
        @click="activeTab = tab.key"
      >
        {{ tab.label }}
        <span v-if="tab.key === 'due' && summary.due > 0" class="tab-count">{{ summary.due }}</span>
      </button>
    </div>

    <!-- 案例列表 -->
    <div class="table-card">
      <el-table v-loading="loading" :data="filteredCases" stripe style="width: 100%">
        <el-table-column label="案例" width="150">
          <template #default="{ row }">
            <div class="case-cell">
              <span class="user-code">{{ row.userCode }}</span>
              <AppStatusBadge :tone="riskConfig[row.riskLevel]?.tag" size="sm">
                {{ riskConfig[row.riskLevel]?.label ?? row.riskLevel }}
              </AppStatusBadge>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="triggerContent" label="触发内容摘要" min-width="220" show-overflow-tooltip />
        <el-table-column label="最近跟进" min-width="220">
          <template #default="{ row }">
            <div v-if="row.lastFollowUpContent" class="last-follow">
              <span class="action-tag">{{ actionConfig[row.lastActionType as string]?.label ?? row.lastActionType }}</span>
              <span class="follow-text">{{ row.lastFollowUpContent }}</span>
              <span class="follow-time">{{ formatTime(row.lastFollowUpTime) }}</span>
            </div>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
        <el-table-column label="回访提醒" width="170">
          <template #default="{ row }">
            <AppStatusBadge v-if="row.remindDue" tone="danger">
              <el-icon style="vertical-align: -2px"><Bell /></el-icon>
              已逾期
            </AppStatusBadge>
            <AppStatusBadge v-else-if="row.nextRemindAt" tone="warning">
              {{ formatTime(row.nextRemindAt) }}
            </AppStatusBadge>
            <span v-else class="muted">未安排</span>
          </template>
        </el-table-column>
        <el-table-column label="新回复" width="90">
          <template #default="{ row }">
            <el-badge v-if="row.unreadUserMessages > 0" :value="row.unreadUserMessages" type="danger">
              <span class="badge-spacer" />
            </el-badge>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="430" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" :icon="View" @click="viewSession(row)">会话</el-button>
            <el-button link type="success" :icon="ChatDotRound" @click="openChat(row)">沟通</el-button>
            <el-button link type="info" :icon="Document" @click="openRecords(row)">记录</el-button>
            <template v-if="row.status === 'processing'">
              <el-button link type="primary" :icon="EditPen" @click="openFollowUp(row)">跟进</el-button>
              <el-button v-if="row.remindDue" link type="warning" @click="openReturnVisit(row)">完成回访</el-button>
              <el-button link type="danger" :icon="Promotion" @click="openEscalate(row)">外部转介</el-button>
              <el-button link type="warning" @click="openCounselorTransfer(row)">转给疏导师</el-button>
              <el-button link type="success" :icon="CircleCheck" @click="openClose(row)">结案</el-button>
            </template>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty description="暂无跟进案例" />
        </template>
      </el-table>
    </div>

    <!-- 在线沟通抽屉 -->
    <CommunicationDrawer
      v-model="drawerVisible"
      :alert-id="drawerAlertId || undefined"
      :peer-name="drawerPeerName"
      role="counselor"
      :can-send="true"
    />

    <!-- 填写跟进 -->
    <el-dialog v-model="followUpDialog" title="填写跟进记录" width="520px" destroy-on-close>
      <el-form label-position="top">
        <el-form-item label="跟进内容">
          <el-input v-model="followUpForm.content" type="textarea" :rows="4" maxlength="1000" show-word-limit placeholder="记录本次沟通/评估情况、来访者状态与处理建议" />
        </el-form-item>
        <el-form-item>
          <el-switch v-model="followUpForm.enableRemind" active-text="安排回访提醒" />
        </el-form-item>
        <el-form-item v-if="followUpForm.enableRemind">
          <el-date-picker
            v-model="followUpForm.remindAt"
            type="datetime"
            placeholder="选择回访提醒时间"
            value-format="YYYY-MM-DDTHH:mm:ss"
            style="width: 100%"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="followUpDialog = false">取消</el-button>
        <el-button type="primary" @click="submitFollowUp">保存</el-button>
      </template>
    </el-dialog>

    <!-- 完成回访 -->
    <el-dialog v-model="returnDialog" title="完成回访" width="520px" destroy-on-close>
      <el-input v-model="returnContent" type="textarea" :rows="4" maxlength="1000" show-word-limit placeholder="记录本次回访情况与来访者状态" />
      <template #footer>
        <el-button @click="returnDialog = false">取消</el-button>
        <el-button type="primary" @click="submitReturnVisit">提交</el-button>
      </template>
    </el-dialog>

    <!-- 转介升级 -->
    <CounselorTransferDialog
      v-model="counselorTransferVisible"
      :alert-id="counselorTransferAlertId"
      :user-code="counselorTransferUserCode"
      @success="loadCases()"
    />

    <el-dialog v-model="escalateDialog" title="转介升级" width="560px" destroy-on-close>
      <el-form label-position="top">
        <el-form-item label="转介类型">
          <el-radio-group v-model="escalateForm.escalationType">
            <el-radio-button value="HOTLINE">危机热线</el-radio-button>
            <el-radio-button value="HOSPITAL">专业医院</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item :label="escalateForm.escalationType === 'HOTLINE' ? '热线资源' : '医院 / 门诊资源'">
          <el-input v-model="escalateForm.resource" placeholder="填写机构名称与联系方式" />
        </el-form-item>
        <el-form-item label="转介原因">
          <el-input v-model="escalateForm.reason" type="textarea" :rows="3" maxlength="500" show-word-limit placeholder="说明本次需要转介升级的判断依据" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="escalateDialog = false">取消</el-button>
        <el-button type="danger" @click="submitEscalate">确认转介</el-button>
      </template>
    </el-dialog>

    <!-- 结案 -->
    <el-dialog v-model="closeDialog" title="结案记录" width="520px" destroy-on-close>
      <el-input v-model="closeContent" type="textarea" :rows="4" maxlength="1000" show-word-limit placeholder="总结处理过程、来访者当前状态与结案结论" />
      <template #footer>
        <el-button @click="closeDialog = false">取消</el-button>
        <el-button type="success" @click="submitClose">确认结案</el-button>
      </template>
    </el-dialog>

    <!-- 跟进记录时间线 -->
    <el-dialog v-model="recordsDialog" title="跟进记录" width="620px" destroy-on-close>
      <div v-loading="recordsLoading" class="records-list">
        <div v-for="r in records" :key="r.id" class="record-item">
          <AppStatusBadge :tone="actionConfig[r.actionType]?.tag" size="sm">
            {{ actionConfig[r.actionType]?.label ?? r.actionType }}
          </AppStatusBadge>
          <div class="record-main">
            <p class="record-content">{{ r.content || "—" }}</p>
            <p v-if="r.referralResource" class="record-referral">转介资源：{{ r.referralResource }}</p>
            <div class="record-meta">
              <span>{{ r.counselorName || "疏导师" }}</span>
              <span>{{ formatTime(r.createTime) }}</span>
              <span v-if="r.nextCallbackTime">下次回访：{{ formatTime(r.nextCallbackTime) }}</span>
            </div>
          </div>
        </div>
        <el-empty v-if="!recordsLoading && records.length === 0" description="暂无跟进记录" />
      </div>
    </el-dialog>
  </div>
</template>

<style scoped>
.followup-page {
  max-width: 1400px;
  margin: 0 auto;
}

.page-header {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  margin-bottom: 18px;
}

.page-title {
  font-size: 22px;
  font-weight: 700;
  color: #1f2d2a;
  margin: 0 0 6px;
}

.page-subtitle {
  font-size: 14px;
  color: #6b7973;
  margin: 0;
}

.stat-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 14px;
  margin-bottom: 16px;
}

.stat-card {
  background: #fff;
  border-radius: 12px;
  padding: 16px 18px;
  border: 1px solid rgba(47, 107, 98, 0.10);
  box-shadow: 0 2px 10px rgba(0, 0, 0, 0.03);
}

.stat-label {
  font-size: 13px;
  color: #6b7973;
}

.stat-value {
  font-size: 26px;
  font-weight: 700;
  color: #1f2d2a;
  margin-top: 4px;
}

.stat-card.warn .stat-value { color: #a9773e; }
.stat-card.ok .stat-value { color: #4f7f65; }
.stat-card.unread .stat-value { color: #b5443e; }

.tab-bar {
  display: flex;
  gap: 8px;
  margin-bottom: 14px;
}

.tab-btn {
  border: none;
  background: #fff;
  color: #4f5f59;
  padding: 7px 16px;
  border-radius: 8px;
  cursor: pointer;
  font-size: 14px;
  border: 1px solid rgba(47, 107, 98, 0.12);
  transition: all 0.2s;
}

.tab-btn.active {
  background: rgba(47, 107, 98, 0.10);
  color: #2f6b62;
  font-weight: 600;
}

.tab-count {
  display: inline-block;
  margin-left: 5px;
  background: #b5443e;
  color: #fff;
  border-radius: 8px;
  font-size: 13px;
  padding: 0 6px;
  line-height: 16px;
}

.table-card {
  background: #fff;
  border-radius: 14px;
  padding: 8px 16px 16px;
  border: 1px solid rgba(47, 107, 98, 0.08);
  box-shadow: 0 2px 10px rgba(0, 0, 0, 0.04);
}

.case-cell {
  display: flex;
  flex-direction: column;
  gap: 5px;
  align-items: flex-start;
}

.user-code {
  font-weight: 600;
  color: #2f6b62;
  font-family: "Consolas", monospace;
}

.last-follow {
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.action-tag {
  align-self: flex-start;
  font-size: 13px;
  color: #2f6b62;
  background: rgba(47, 107, 98, 0.10);
  border-radius: 4px;
  padding: 1px 6px;
}

.follow-text {
  font-size: 14px;
  color: #4f5f59;
  overflow: hidden;
  text-overflow: ellipsis;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
}

.follow-time {
  font-size: 13px;
  color: #8a9691;
}

.muted {
  color: #8a9691;
}

.badge-spacer {
  display: inline-block;
  width: 26px;
}

.records-list {
  max-height: 60vh;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.record-item {
  display: flex;
  gap: 12px;
  align-items: flex-start;
}

.record-main {
  flex: 1;
  background: #f7f9fc;
  border-radius: 10px;
  padding: 10px 14px;
}

.record-content {
  margin: 0;
  font-size: 14px;
  line-height: 1.7;
  color: #1f2d2a;
  white-space: pre-wrap;
}

.record-referral {
  margin: 6px 0 0;
  font-size: 12.5px;
  color: #a9773e;
}

.record-meta {
  display: flex;
  gap: 12px;
  font-size: 13px;
  color: #b3b8c0;
  margin-top: 6px;
}

@media (max-width: 900px) {
  .stat-grid {
    grid-template-columns: repeat(2, 1fr);
  }
}

.followup-attention {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 16px;
  padding: 14px 16px;
  border: 1px solid rgba(217, 154, 69, 0.24);
  border-radius: var(--mb-radius-lg);
  color: var(--mb-warning);
  background: #fffbf3;
  box-shadow: var(--mb-shadow-sm);
}

.followup-attention div { flex: 1; min-width: 0; }
.followup-attention strong { display: block; color: var(--mb-text); font-size: 14px; }
.followup-attention span { display: block; margin-top: 4px; color: var(--mb-text-muted); font-size: 13px; }

@media (max-width: 768px) {
  .followup-attention { align-items: flex-start; flex-wrap: wrap; }
  .followup-attention .el-button { width: 100%; }
}</style>
