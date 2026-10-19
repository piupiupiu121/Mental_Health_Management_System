<script setup lang="ts">
import { computed, onMounted, ref } from "vue";
import { useRoute } from "vue-router";
import { ElMessage } from "element-plus";
import { Bell, Document, Paperclip, Refresh } from "@element-plus/icons-vue";
import {
  downloadFeedbackAttachment,
  getFeedbackNotifications,
  getFeedbackUnreadCount,
  getMyFeedbackCase,
  getMyFeedbackCases,
  readFeedbackNotification,
  replyFeedback,
  submitFeedback,
} from "@/api/feedback";
import type { FeedbackAttachment, FeedbackCase, FeedbackDetail, FeedbackNotification } from "@/api/feedback";

const route = useRoute();
const loading = ref(false);
const detailLoading = ref(false);
const submitting = ref(false);
const replying = ref(false);
const cases = ref<FeedbackCase[]>([]);
const selectedCase = ref<FeedbackCase | null>(null);
const detail = ref<FeedbackDetail | null>(null);
const notifications = ref<FeedbackNotification[]>([]);
const notificationOpen = ref(false);
const unreadCount = ref(0);
const scores = ref({
  overallScore: 0,
  responseSpeedScore: 0,
  professionalismScore: 0,
  communicationScore: 0,
  helpfulnessScore: 0,
});
const comment = ref("");
const initialFiles = ref<File[]>([]);
const replyText = ref("");
const replyFiles = ref<File[]>([]);
const ratingItems = [
  { key: "overallScore", label: "总体评分" },
  { key: "responseSpeedScore", label: "响应速度" },
  { key: "professionalismScore", label: "专业程度" },
  { key: "communicationScore", label: "沟通体验" },
  { key: "helpfulnessScore", label: "实际帮助程度" },
] as const;
const statusText: Record<string, string> = { pending: "待处理", read: "已读", replied: "已回复", processed: "已处理" };
const riskText: Record<string, string> = { high: "高风险", medium: "中风险", low: "低风险" };
const canEdit = computed(() => Boolean(detail.value?.editable && !detail.value?.locked));
const hasSubmitted = computed(() => Boolean(detail.value?.id));

function formatTime(value?: string) { return value ? value.replace("T", " ").slice(0, 16) : "—"; }
function fileSize(size: number) {
  if (size < 1024) return `${size} B`;
  if (size < 1024 * 1024) return `${(size / 1024).toFixed(1)} KB`;
  return `${(size / 1024 / 1024).toFixed(1)} MB`;
}

async function loadCases() {
  loading.value = true;
  try {
    const res = await getMyFeedbackCases();
    if (res.code === 200 && res.data) {
      cases.value = res.data;
      const queryId = Number(route.query.alertId);
      const target = Number.isFinite(queryId)
        ? cases.value.find((item) => item.alertId === queryId)
        : cases.value.find((item) => item.alertId === selectedCase.value?.alertId) || cases.value[0];
      if (target) await selectCase(target);
    }
  } catch {
    cases.value = [];
  } finally { loading.value = false; }
}

async function selectCase(item: FeedbackCase) {
  selectedCase.value = item;
  detailLoading.value = true;
  try {
    const res = await getMyFeedbackCase(item.alertId);
    if (res.code === 200 && res.data) {
      detail.value = res.data;
      scores.value = {
        overallScore: res.data.overallScore || 0,
        responseSpeedScore: res.data.responseSpeedScore || 0,
        professionalismScore: res.data.professionalismScore || 0,
        communicationScore: res.data.communicationScore || 0,
        helpfulnessScore: res.data.helpfulnessScore || 0,
      };
      comment.value = res.data.comment || "";
      initialFiles.value = [];
      replyText.value = "";
      replyFiles.value = [];
    }
  } catch {
    detail.value = null;
  } finally { detailLoading.value = false; }
}

async function submit() {
  if (!selectedCase.value) return;
  if (ratingItems.some((item) => !scores.value[item.key])) {
    ElMessage.warning("请完成全部五项评分");
    return;
  }
  submitting.value = true;
  try {
    const res = await submitFeedback(selectedCase.value.alertId, scores.value, initialFiles.value);
    if (res.code === 200) {
      ElMessage.success(hasSubmitted.value ? "反馈已更新" : "反馈提交成功");
      await loadCases();
    }
  } catch {
    // 响应拦截器统一提示
  } finally { submitting.value = false; }
}

function pickFiles(event: Event, target: "initial" | "reply") {
  const input = event.target as HTMLInputElement;
  const files = Array.from(input.files || []);
  if (files.length > 5) { ElMessage.warning("每条消息最多选择5个附件"); input.value = ""; return; }
  if (files.some((file) => file.size > 10 * 1024 * 1024)) { ElMessage.warning("单个附件不能超过10MB"); input.value = ""; return; }
  if (target === "initial") initialFiles.value = files; else replyFiles.value = files;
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
    }
  } catch {
    // 响应拦截器统一提示
  } finally { replying.value = false; }
}

async function openNotifications() {
  notificationOpen.value = true;
  try {
    const res = await getFeedbackNotifications();
    if (res.code === 200) notifications.value = res.data || [];
  } catch {
    // 响应拦截器统一提示
  }
}
async function refreshUnread() {
  try {
    const res = await getFeedbackUnreadCount();
    if (res.code === 200) unreadCount.value = res.data?.count || 0;
  } catch {
    unreadCount.value = 0;
  }
}
async function handleNotification(item: FeedbackNotification) {
  if (!item.isRead) { await readFeedbackNotification(item.id); item.isRead = true; await refreshUnread(); }
  notificationOpen.value = false;
  if (item.alertId) {
    const target = cases.value.find((entry) => entry.alertId === item.alertId);
    if (target) await selectCase(target);
  }
}
async function downloadAttachment(item: FeedbackAttachment) {
  try { await downloadFeedbackAttachment(item); } catch { ElMessage.error("附件下载失败"); }
}

onMounted(async () => { await Promise.all([loadCases(), refreshUnread()]); });
</script>

<template>
  <div class="feedback-page">
    <div class="page-head">
      <div><h2>案例反馈</h2><p>对已接警的疏导师服务进行评分、补充沟通与附件说明</p></div>
      <el-badge :value="unreadCount" :hidden="unreadCount === 0" type="danger">
        <el-button :icon="Bell" @click="openNotifications">反馈通知</el-button>
      </el-badge>
    </div>
    <div class="feedback-layout">
      <aside class="case-list" v-loading="loading">
        <button class="refresh-btn" @click="loadCases"><el-icon><Refresh /></el-icon>刷新案例</button>
        <div v-for="item in cases" :key="item.alertId" class="case-item" :class="{ active: selectedCase?.alertId === item.alertId }" @click="selectCase(item)">
          <div class="case-title">案例 #{{ item.alertId }}</div>
          <div class="case-sub">{{ item.counselorName || "心理疏导师" }}</div>
          <div class="case-tags">
            <el-tag size="small" :type="item.riskLevel === 'high' ? 'danger' : item.riskLevel === 'medium' ? 'warning' : 'info'">{{ riskText[item.riskLevel] }}</el-tag>
            <el-tag size="small" type="success" v-if="item.submitted">已反馈</el-tag>
            <el-tag size="small" type="info" v-if="item.locked">已锁定</el-tag>
          </div>
        </div>
        <el-empty v-if="!loading && cases.length === 0" description="暂无已接警案例" />
      </aside>
      <main class="detail-panel" v-loading="detailLoading">
        <template v-if="selectedCase && detail">
          <div class="case-head">
            <div>
              <h3>案例 #{{ selectedCase.alertId }} · {{ selectedCase.counselorName || "心理疏导师" }}</h3>
              <p v-if="detail.locked">反馈已锁定，仅可查看历史记录</p>
              <p v-else-if="!detail.editable">当前案例暂不可提交反馈</p>
            </div>
            <el-tag v-if="detail.status" effect="plain">{{ statusText[detail.status] || detail.status }}</el-tag>
          </div>
          <el-card class="rating-card" shadow="never">
            <div v-for="item in ratingItems" :key="item.key" class="rating-row">
              <span>{{ item.label }}</span>
              <el-rate v-model="scores[item.key]" :disabled="!canEdit" show-score score-template="{value} 星" />
            </div>
            <el-input v-model="comment" type="textarea" :rows="3" maxlength="1000" show-word-limit :disabled="!canEdit" placeholder="补充说明（选填）" />
            <div class="file-row" v-if="canEdit">
              <label class="file-picker"><el-icon><Paperclip /></el-icon>选择附件<input type="file" multiple accept=".jpg,.jpeg,.png,.webp,.gif,.pdf,.doc,.docx,.txt" @change="pickFiles($event, 'initial')" /></label>
              <span v-for="file in initialFiles" :key="file.name" class="file-chip">{{ file.name }}</span>
            </div>
            <el-button type="primary" :loading="submitting" :disabled="!canEdit" @click="submit">{{ hasSubmitted ? "更新反馈" : "提交反馈" }}</el-button>
          </el-card>
          <el-card v-if="detail.history.length" shadow="never" class="history-card">
            <template #header><span>评分历史</span></template>
            <div v-for="history in detail.history" :key="history.id" class="history-row">
              <div class="history-head"><strong>版本 {{ history.version }}</strong><span>{{ formatTime(history.createTime) }}</span><el-tag size="small" type="info">{{ history.changeType === "CREATE" ? "首次提交" : "更新" }}</el-tag></div>
              <div>总体 {{ history.overallScore }} 星 · 响应 {{ history.responseSpeedScore }} 星 · 专业 {{ history.professionalismScore }} 星 · 沟通 {{ history.communicationScore }} 星 · 帮助 {{ history.helpfulnessScore }} 星</div>
              <p v-if="history.comment">{{ history.comment }}</p>
              <div class="attachment-list"><button v-for="file in history.attachments" :key="file.id" type="button" @click="downloadAttachment(file)"><el-icon><Document /></el-icon>{{ file.originalName }}（{{ fileSize(file.fileSize) }}）</button></div>
            </div>
          </el-card>
          <el-card v-if="detail.id" shadow="never" class="conversation-card">
            <template #header><span>反馈沟通</span></template>
            <div class="message-list">
              <div v-for="message in detail.messages" :key="message.id" class="message" :class="message.senderRole">
                <div class="message-meta">{{ message.senderName }} · {{ formatTime(message.createTime) }}</div>
                <div class="message-bubble">{{ message.content }}</div>
                <div class="attachment-list"><button v-for="file in message.attachments" :key="file.id" type="button" @click="downloadAttachment(file)"><el-icon><Paperclip /></el-icon>{{ file.originalName }}</button></div>
              </div>
            </div>
            <div v-if="!detail.locked" class="reply-box">
              <el-input v-model="replyText" type="textarea" :rows="2" maxlength="1000" show-word-limit placeholder="继续补充反馈内容" />
              <div class="reply-actions">
                <label class="file-picker"><el-icon><Paperclip /></el-icon>添加附件<input type="file" multiple accept=".jpg,.jpeg,.png,.webp,.gif,.pdf,.doc,.docx,.txt" @change="pickFiles($event, 'reply')" /></label>
                <span v-for="file in replyFiles" :key="file.name" class="file-chip">{{ file.name }}</span>
                <el-button type="primary" :loading="replying" @click="sendReply">发送</el-button>
              </div>
            </div>
          </el-card>
        </template>
        <el-empty v-else description="请选择左侧案例" />
      </main>
    </div>
    <el-drawer v-model="notificationOpen" title="反馈通知" size="360px">
      <el-empty v-if="notifications.length === 0" description="暂无通知" />
      <button v-for="item in notifications" :key="item.id" class="notification-item" :class="{ unread: !item.isRead }" @click="handleNotification(item)">
        <strong>{{ item.title }}</strong><span>{{ item.content }}</span><small>{{ formatTime(item.createTime) }}</small>
      </button>
    </el-drawer>
  </div>
</template>

<style scoped>
.feedback-page { max-width:1280px; margin:0 auto; }.page-head{display:flex;justify-content:space-between;align-items:center;margin-bottom:16px}.page-head h2{margin:0;color:var(--mb-text)}.page-head p{margin:6px 0 0;color:var(--mb-text-muted);font-size: 14px}.feedback-layout{display:flex;gap:16px;align-items:flex-start}.case-list{width:280px;flex-shrink:0;background:#fff;border-radius:12px;padding:10px;border:1px solid rgba(47, 107, 98,.12)}.refresh-btn{width:100%;margin-bottom:8px;border:0;background:#f7f4ed;color:#2f6b62;padding:9px;border-radius:8px;cursor:pointer;display:flex;gap:6px;justify-content:center}.case-item{padding:12px;border-radius:10px;cursor:pointer;border:1px solid transparent;margin-bottom:6px}.case-item:hover,.case-item.active{background:#dfeae5;border-color:rgba(47, 107, 98,.22)}.case-title{font-weight:600;color:var(--mb-text)}.case-sub{color:var(--mb-text-secondary);font-size: 14px;margin:5px 0}.case-tags{display:flex;gap:5px;flex-wrap:wrap}.detail-panel{flex:1;min-width:0}.case-head{display:flex;justify-content:space-between;align-items:center;margin-bottom:12px}.case-head h3{margin:0}.case-head p{margin:5px 0;color:#a9773e;font-size: 14px}.rating-card,.history-card,.conversation-card{margin-bottom:14px;border:1px solid rgba(47, 107, 98,.12)}.rating-row{display:flex;align-items:center;justify-content:space-between;margin-bottom:10px}.rating-row>span{color:var(--mb-text-secondary);font-size: 14px}.file-row,.reply-actions{display:flex;align-items:center;gap:8px;flex-wrap:wrap;margin:12px 0}.file-picker{display:inline-flex;align-items:center;gap:5px;color:#2f6b62;cursor:pointer;border:1px dashed #b7cbc5;border-radius:8px;padding:7px 10px}.file-picker input{display:none}.file-chip{background:var(--mb-bg);padding:5px 8px;border-radius:6px;font-size: 13px;color:var(--mb-text-secondary)}.history-row{padding:10px 0;border-bottom:1px dashed #dfe4de;color:var(--mb-text-secondary);font-size: 14px}.history-row:last-child{border-bottom:0}.history-head{display:flex;gap:10px;align-items:center;margin-bottom:7px}.attachment-list{display:flex;flex-direction:column;gap:5px;margin-top:7px}.attachment-list button{border:0;background:transparent;color:#2f6b62;cursor:pointer;text-align:left;padding:0}.message-list{max-height:420px;overflow:auto;padding:4px}.message{margin-bottom:12px}.message.user{text-align:left}.message.counselor,.message.admin{text-align:right}.message-meta{font-size: 13px;color:var(--mb-text-muted);margin-bottom:4px}.message-bubble{display:inline-block;text-align:left;background:#f7f4ed;border-radius:10px;padding:9px 12px;max-width:80%;white-space:pre-wrap}.message.user .message-bubble{background:#f7f4ed}.message.counselor .message-bubble,.message.admin .message-bubble{background:#dfeae5}.message.system{text-align:center;color:var(--mb-text-muted)}.message.system .message-bubble{background:#f7f4ed;font-size: 13px}.reply-box{border-top:1px solid #dfe4de;padding-top:12px}.notification-item{width:100%;border:0;border-bottom:1px solid #dfe4de;background:#fff;text-align:left;padding:12px 4px;cursor:pointer;display:flex;flex-direction:column;gap:5px}.notification-item.unread strong{color:#2f6b62}.notification-item span,.notification-item small{color:var(--mb-text-muted)}@media(max-width:900px){.feedback-layout{flex-direction:column}.case-list{width:100%;box-sizing:border-box}.detail-panel{width:100%}}

/* Final visual pass */
.feedback-page { max-width: 1180px; }
.page-head { align-items: flex-end; padding-bottom: 16px; border-bottom: 1px solid var(--mb-border); }
.page-head h2 { font-size: 24px; font-weight: 650; letter-spacing: -0.3px; }
.feedback-layout { gap: 12px; }
.case-list { width: 270px; border-color: var(--mb-border); background: var(--mb-card); box-shadow: none; }
.refresh-btn { border: 1px solid var(--mb-border); background: var(--mb-surface-muted); }
.case-item { border-radius: var(--mb-radius-sm); }
.case-item:hover, .case-item.active { border-color: var(--mb-primary); background: var(--mb-primary-soft); }
.rating-card, .history-card, .conversation-card { border-color: var(--mb-border); border-radius: var(--mb-radius-lg); box-shadow: none; }
.case-head p { color: var(--mb-text-muted); }
.file-picker { border-radius: var(--mb-radius-sm); }
.file-chip { border: 1px solid var(--mb-border); border-radius: 4px; background: var(--mb-surface-muted); }
.message-bubble { border: 1px solid var(--mb-border); border-radius: 8px; background: var(--mb-surface-muted); }
.message.counselor .message-bubble, .message.admin .message-bubble { background: var(--mb-primary-soft); }
.reply-box { border-top-color: var(--mb-border); }
.notification-item { border-bottom-color: var(--mb-border); }
@media (max-width: 900px) { .case-list { width: 100%; } }
</style>