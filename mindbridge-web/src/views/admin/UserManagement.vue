<script setup lang="ts">
import AppFilterBar from "@/components/common/AppFilterBar.vue";
import AppPageHeader from "@/components/common/AppPageHeader.vue";
import AppTableCard from "@/components/common/AppTableCard.vue";
import AppEmptyState from "@/components/common/AppEmptyState.vue";
import AppStatusBadge from "@/components/common/AppStatusBadge.vue";
import AppConfirmDialog from "@/components/common/AppConfirmDialog.vue";
import { onMounted, reactive, ref } from "vue";
import { ElMessage } from "element-plus";
import { Refresh, Search, User } from "@element-plus/icons-vue";
import { getAdminUserDetail, getAdminUsers, resetAdminUserPassword, updateAdminUser, updateAdminUserStatus } from "@/api/admin";
import type { AdminUser, AdminUserDetail } from "@/api/admin";

const loading = ref(false);
const rows = ref<AdminUser[]>([]);
const total = ref(0);
const page = ref(1);
const size = ref(20);
const filters = reactive({ keyword: "", role: "user", status: undefined as number | undefined });
const detailOpen = ref(false);
const detail = ref<AdminUserDetail | null>(null);
const editOpen = ref(false);
const editForm = reactive({ id: 0, nickname: "", phone: "", email: "" });
const passwordOpen = ref(false);
const temporaryPassword = ref("");
const resettingId = ref<number | null>(null);
const confirmOpen = ref(false);
const confirmTitle = ref("");
const confirmDescription = ref("");
const confirmText = ref("确认");
const confirmTone = ref<"primary" | "warning" | "danger">("warning");
const confirmLoading = ref(false);
let pendingConfirm: (() => Promise<void>) | null = null;

function askForConfirmation(options: {
  title: string;
  description: string;
  confirmText: string;
  tone: "primary" | "warning" | "danger";
  action: () => Promise<void>;
}) {
  confirmTitle.value = options.title;
  confirmDescription.value = options.description;
  confirmText.value = options.confirmText;
  confirmTone.value = options.tone;
  pendingConfirm = options.action;
  confirmOpen.value = true;
}

async function runConfirmedAction() {
  if (!pendingConfirm) return;
  confirmLoading.value = true;
  try {
    await pendingConfirm();
    confirmOpen.value = false;
    pendingConfirm = null;
  } finally {
    confirmLoading.value = false;
  }
}

function formatTime(value?: string) { return value ? value.replace("T", " ").slice(0, 16) : "—"; }
function roleLabel(role: string) { return { user: "来访者", counselor: "疏导师", admin: "管理员" }[role] || role; }
function statusLabel(status: number) { return status === 1 ? "启用" : "禁用"; }

async function loadData() {
  loading.value = true;
  try {
    const res = await getAdminUsers({ role: filters.role || undefined, status: filters.status, keyword: filters.keyword || undefined, page: page.value, size: size.value });
    if (res.code === 200 && res.data) { rows.value = res.data.records; total.value = res.data.total; }
  } finally { loading.value = false; }
}

function search() { page.value = 1; loadData(); }
function resetFilters() { filters.keyword = ""; filters.role = ""; filters.status = undefined; search(); }
function handleSizeChange(value: number) { size.value = value; page.value = 1; loadData(); }

async function openDetail(row: AdminUser) {
  const res = await getAdminUserDetail(row.id);
  if (res.code === 200 && res.data) { detail.value = res.data; detailOpen.value = true; }
}
function openEdit(row: AdminUser) {
  editForm.id = row.id; editForm.nickname = row.nickname || ""; editForm.phone = row.phone || ""; editForm.email = row.email || "";
  editOpen.value = true;
}
async function saveEdit() {
  await updateAdminUser(editForm.id, { nickname: editForm.nickname, phone: editForm.phone, email: editForm.email });
  ElMessage.success("账号资料已更新"); editOpen.value = false; loadData();
}
function changeStatus(row: AdminUser, status: 0 | 1) {
  askForConfirmation({
    title: status === 1 ? "启用账号" : "禁用账号",
    description: status === 1
      ? `启用后，账号「${row.username}」可以重新登录系统。`
      : `禁用后，账号「${row.username}」将无法登录，但历史数据会保留。`,
    confirmText: status === 1 ? "确认启用" : "确认禁用",
    tone: status === 1 ? "primary" : "danger",
    action: async () => {
      await updateAdminUserStatus(row.id, status);
      ElMessage.success("状态已更新");
      await loadData();
    },
  });
}
function resetPassword(row: AdminUser) {
  askForConfirmation({
    title: "重置登录密码",
    description: `系统将为「${row.username}」生成新的临时密码。原密码会立即失效。`,
    confirmText: "确认重置",
    tone: "warning",
    action: async () => {
      const res = await resetAdminUserPassword(row.id);
      if (res.code === 200 && res.data) {
        temporaryPassword.value = res.data.password;
        resettingId.value = row.id;
        passwordOpen.value = true;
      }
    },
  });
}
onMounted(loadData);
</script><template>
  <div class="page">
    <AppPageHeader title="来访者管理" subtitle="管理平台全部用户账号、角色与启用状态。"><template #actions><el-button :icon="Refresh" :loading="loading" @click="loadData">刷新</el-button></template></AppPageHeader>
    <AppFilterBar><div class="filters"><el-input v-model="filters.keyword" clearable placeholder="用户名 / 昵称 / 手机号 / 邮箱" style="width:260px" @keyup.enter="search"><template #prefix><el-icon><Search /></el-icon></template></el-input><el-select v-model="filters.role" clearable placeholder="全部角色" style="width:140px"><el-option label="来访者" value="user" /><el-option label="疏导师" value="counselor" /><el-option label="管理员" value="admin" /></el-select><el-select v-model="filters.status" clearable placeholder="全部状态" style="width:130px"><el-option label="启用" :value="1" /><el-option label="禁用" :value="0" /></el-select><el-button type="primary" :icon="Search" @click="search">查询</el-button><el-button @click="resetFilters">重置</el-button></div></AppFilterBar>
    <AppTableCard title="账号列表" description="按关键词筛选账号，并在列表中完成状态维护与密码重置。" :count="total">
      <el-table v-loading="loading" :data="rows" stripe>
        <el-table-column label="账号" min-width="180"><template #default="{ row }"><div class="account-cell"><el-avatar :size="34" :icon="User" /><div><strong>{{ row.nickname || row.username }}</strong><span>{{ row.username }}</span></div></div></template></el-table-column>
        <el-table-column label="角色" width="100"><template #default="{ row }"><AppStatusBadge tone="neutral" :dot="false">{{ roleLabel(row.role) }}</AppStatusBadge></template></el-table-column>
        <el-table-column label="状态" width="90"><template #default="{ row }"><AppStatusBadge :tone="row.status === 1 ? 'success' : 'danger'">{{ statusLabel(row.status) }}</AppStatusBadge></template></el-table-column>
        <el-table-column prop="phone" label="手机号" width="140"><template #default="{ row }">{{ row.phone || "—" }}</template></el-table-column>
        <el-table-column prop="email" label="邮箱" min-width="180"><template #default="{ row }">{{ row.email || "—" }}</template></el-table-column>
        <el-table-column label="最近登录" width="160"><template #default="{ row }">{{ formatTime(row.lastLoginTime) }}</template></el-table-column>
        <el-table-column label="注册时间" width="160"><template #default="{ row }">{{ formatTime(row.createTime) }}</template></el-table-column>
        <el-table-column label="操作" width="230" fixed="right"><template #default="{ row }"><el-button link type="primary" @click="openDetail(row)">详情</el-button><el-button link @click="openEdit(row)">编辑</el-button><el-button link :type="row.status === 1 ? 'danger' : 'success'" @click="changeStatus(row, row.status === 1 ? 0 : 1)">{{ row.status === 1 ? "禁用" : "启用" }}</el-button><el-button link type="warning" @click="resetPassword(row)">重置密码</el-button></template></el-table-column>
        <template #empty><AppEmptyState compact title="暂无账号数据" description="调整筛选条件，或等待新用户注册后再查看。" /></template>
      </el-table>
      <div class="pager"><el-pagination v-model:current-page="page" :page-size="size" :total="total" layout="total, sizes, prev, pager, next" @current-change="loadData" @size-change="handleSizeChange" /></div>
    </AppTableCard>
    <el-dialog v-model="detailOpen" title="账号详情" width="620px"><template v-if="detail"><div class="detail-grid"><div><span>用户名</span><strong>{{ detail.username }}</strong></div><div><span>昵称</span><strong>{{ detail.nickname || "—" }}</strong></div><div><span>角色</span><strong>{{ roleLabel(detail.role) }}</strong></div><div><span>状态</span><strong>{{ statusLabel(detail.status) }}</strong></div><div><span>手机号</span><strong>{{ detail.phone || "—" }}</strong></div><div><span>邮箱</span><strong>{{ detail.email || "—" }}</strong></div><div><span>测评记录</span><strong>{{ detail.assessmentCount }}</strong></div><div><span>情绪打卡</span><strong>{{ detail.checkinCount }}</strong></div><div><span>对话会话</span><strong>{{ detail.conversationCount }}</strong></div><div><span>触发预警</span><strong>{{ detail.alertCount }}</strong></div><div v-if="detail.role === 'counselor'"><span>承接案例</span><strong>{{ detail.assignedAlertCount }}</strong></div><div v-if="detail.role === 'counselor'"><span>服务评分</span><strong>{{ detail.averageFeedbackScore.toFixed(1) }}</strong></div></div></template></el-dialog>
    <el-dialog v-model="editOpen" title="编辑账号资料" width="460px"><el-form label-width="72px"><el-form-item label="昵称"><el-input v-model="editForm.nickname" maxlength="50" /></el-form-item><el-form-item label="手机号"><el-input v-model="editForm.phone" maxlength="20" /></el-form-item><el-form-item label="邮箱"><el-input v-model="editForm.email" maxlength="100" /></el-form-item></el-form><template #footer><el-button @click="editOpen = false">取消</el-button><el-button type="primary" @click="saveEdit">保存</el-button></template></el-dialog>
    <AppConfirmDialog v-model="confirmOpen" :title="confirmTitle" :description="confirmDescription" :confirm-text="confirmText" :tone="confirmTone" :loading="confirmLoading" @confirm="runConfirmedAction" />
    <el-dialog v-model="passwordOpen" title="临时密码" width="420px"><el-alert title="请将临时密码安全告知用户，关闭后不会再次显示。" type="warning" :closable="false" /><div class="password-box">{{ temporaryPassword }}</div><template #footer><el-button type="primary" @click="passwordOpen = false">我已记录</el-button></template></el-dialog>
  </div>
</template>
<style scoped>
.page{max-width:1440px;margin:0 auto}.page-head{display:flex;align-items:flex-end;justify-content:space-between;margin-bottom:15px}.page-head h2{margin:0;color:#1f2d2a;font-size: 22px}.page-head p{margin:7px 0 0;color:#6b7973;font-size: 14px}.filter-card,.table-card{border:1px solid #dfe4de;border-radius:14px;box-shadow:0 4px 16px rgba(41,73,104,.045)}.filter-card{margin-bottom:14px}.filter-card :deep(.el-card__body){padding:14px}.filters{display:flex;gap:10px;flex-wrap:wrap}.table-card :deep(.el-card__body){padding:6px 14px 14px}.account-cell{display:flex;align-items:center;gap:9px}.account-cell strong{display:block;color:#1f2d2a;font-size: 14px}.account-cell span{display:block;margin-top:2px;color:#9aa8b6;font-size: 13px}.pager{display:flex;justify-content:flex-end;padding-top:14px}.detail-grid{display:grid;grid-template-columns:repeat(2,1fr);gap:13px}.detail-grid div{padding:10px 12px;border-radius:9px;background:#f7fafc}.detail-grid span{display:block;color:#91a0af;font-size: 13px}.detail-grid strong{display:block;margin-top:4px;color:#1f2d2a;font-size: 14px}.password-box{margin-top:18px;padding:15px;border:1px dashed #d8a757;border-radius:10px;background:#fffaf1;color:#9a671b;font-family:Consolas,monospace;font-size: 24px;font-weight:700;text-align:center;letter-spacing:2px}@media(max-width:700px){.page-head{flex-direction:column;align-items:flex-start;gap:10px}.detail-grid{grid-template-columns:1fr}}
</style>