<script setup lang="ts">
import AppFilterBar from "@/components/common/AppFilterBar.vue";
import AppPageHeader from "@/components/common/AppPageHeader.vue";
import AppTableCard from "@/components/common/AppTableCard.vue";
import AppEmptyState from "@/components/common/AppEmptyState.vue";
import AppStatusBadge from "@/components/common/AppStatusBadge.vue";
import { onMounted, reactive, ref } from "vue";
import { ElMessage, ElMessageBox } from "element-plus";
import { Plus, Refresh, Search } from "@element-plus/icons-vue";
import { createAdminCounselor, getAdminCounselors, resetAdminCounselorPassword, updateAdminCounselor, updateAdminCounselorStatus } from "@/api/admin";
import type { AdminUser } from "@/api/admin";
import { ISSUE_TYPE_OPTIONS, issueTypeLabel } from "@/utils/issueType";

const loading = ref(false);
const rows = ref<AdminUser[]>([]);
const total = ref(0);
const page = ref(1);
const size = ref(20);
const keyword = ref("");
const status = ref<number | undefined>();
const createOpen = ref(false);
const createForm = reactive({ username: "", password: "", nickname: "", phone: "", email: "", specialties: [] as string[] });
const editOpen = ref(false);
const editForm = reactive({ id: 0, nickname: "", phone: "", email: "", specialties: [] as string[] });
const passwordOpen = ref(false);
const temporaryPassword = ref("");

function formatTime(value?: string) { return value ? value.replace("T", " ").slice(0, 16) : "—"; }
function scoreText(value: number) { return value > 0 ? value.toFixed(1) : "—"; }
async function loadData() {
  loading.value = true;
  try {
    const res = await getAdminCounselors({ keyword: keyword.value || undefined, status: status.value, page: page.value, size: size.value });
    if (res.code === 200 && res.data) { rows.value = res.data.records; total.value = res.data.total; }
  } finally { loading.value = false; }
}
function search() { page.value = 1; loadData(); }
function resetFilters() { keyword.value = ""; status.value = undefined; search(); }
function handleSizeChange(value: number) { size.value = value; page.value = 1; loadData(); }
function openCreate() { Object.assign(createForm, { username: "", password: "", nickname: "", phone: "", email: "", specialties: [] }); createOpen.value = true; }
async function createCounselor() {
  if (!createForm.username.trim() || !createForm.password.trim()) { ElMessage.warning("请填写用户名和初始密码"); return; }
  if (createForm.specialties.length === 0) { ElMessage.warning("请至少选择一个擅长方向"); return; }
  await createAdminCounselor({ username: createForm.username, password: createForm.password, nickname: createForm.nickname, phone: createForm.phone, email: createForm.email, specialties: createForm.specialties });
  ElMessage.success("疏导师账号已创建"); createOpen.value = false; loadData();
}
function openEdit(row: AdminUser) { Object.assign(editForm, { id: row.id, nickname: row.nickname || "", phone: row.phone || "", email: row.email || "", specialties: [...(row.specialties || [])] }); editOpen.value = true; }
async function saveEdit() { if (editForm.specialties.length === 0) { ElMessage.warning("请至少选择一个擅长方向"); return; } await updateAdminCounselor(editForm.id, { nickname: editForm.nickname, phone: editForm.phone, email: editForm.email, specialties: editForm.specialties }); ElMessage.success("资料已更新"); editForm.specialties = []; editOpen.value = false; loadData(); }
async function changeStatus(row: AdminUser, next: 0 | 1) { await ElMessageBox.confirm(`确认${next === 1 ? "启用" : "禁用"}疏导师「${row.nickname || row.username}」吗？`, "状态确认", { type: "warning" }); await updateAdminCounselorStatus(row.id, next); ElMessage.success("状态已更新"); loadData(); }
async function resetPassword(row: AdminUser) { await ElMessageBox.confirm(`确认重置「${row.username}」的登录密码吗？`, "重置密码", { type: "warning" }); const res = await resetAdminCounselorPassword(row.id); if (res.code === 200 && res.data) { temporaryPassword.value = res.data.password; passwordOpen.value = true; } }
onMounted(loadData);
</script><template>
  <div class="page">
    <AppPageHeader title="疏导师管理" subtitle="管理疏导师账号、在岗状态、承接量与服务评分。"><template #actions><el-button type="primary" :icon="Plus" @click="openCreate">新增疏导师</el-button></template></AppPageHeader>
    <AppFilterBar>
      <div class="filters">
        <el-input v-model="keyword" clearable placeholder="用户名 / 昵称 / 手机号 / 邮箱" style="width:270px" @keyup.enter="search" />
        <el-select v-model="status" clearable placeholder="全部状态" style="width:130px"><el-option label="在岗" :value="1" /><el-option label="停用" :value="0" /></el-select>
        <el-button type="primary" :icon="Search" @click="search">查询</el-button><el-button @click="resetFilters">重置</el-button><el-button :icon="Refresh" :loading="loading" @click="loadData">刷新</el-button>
      </div>
    </AppFilterBar>
    <AppTableCard title="疏导师列表" description="查看在岗状态、承接量和服务评分。" :count="total">
      <el-table v-loading="loading" :data="rows" stripe>        <el-table-column label="疏导师" min-width="180"><template #default="{ row }"><div class="account-cell"><el-avatar :size="36" :icon="UserFilled" /><div><strong>{{ row.nickname || row.username }}</strong><span>{{ row.username }}</span></div></div></template></el-table-column>
        <el-table-column label="状态" width="90"><template #default="{ row }"><AppStatusBadge :tone="row.status === 1 ? 'success' : 'danger'">{{ row.status === 1 ? "在岗" : "停用" }}</AppStatusBadge></template></el-table-column>
        <el-table-column label="擅长方向" min-width="180"><template #default="{ row }"><div class="specialty-list"><span v-for="item in row.specialties" :key="item" class="specialty-tag">{{ issueTypeLabel(item) }}</span><span v-if="!row.specialties?.length" class="muted">未配置</span></div></template></el-table-column>
        <el-table-column label="承接案例" width="110" align="center"><template #default="{ row }"><strong class="metric">{{ row.assignedAlertCount }}</strong></template></el-table-column>
        <el-table-column label="已结案" width="100" align="center"><template #default="{ row }"><span class="metric success">{{ row.closedAlertCount }}</span></template></el-table-column>
        <el-table-column label="服务评分" width="110" align="center"><template #default="{ row }"><span class="score">{{ scoreText(row.averageFeedbackScore) }}</span></template></el-table-column>
        <el-table-column prop="phone" label="手机号" width="140"><template #default="{ row }">{{ row.phone || "—" }}</template></el-table-column>
        <el-table-column prop="email" label="邮箱" min-width="170"><template #default="{ row }">{{ row.email || "—" }}</template></el-table-column>
        <el-table-column label="最近登录" width="160"><template #default="{ row }">{{ formatTime(row.lastLoginTime) }}</template></el-table-column>
        <el-table-column label="操作" width="210" fixed="right"><template #default="{ row }"><el-button link @click="openEdit(row)">编辑</el-button><el-button link :type="row.status === 1 ? 'danger' : 'success'" @click="changeStatus(row, row.status === 1 ? 0 : 1)">{{ row.status === 1 ? "停用" : "启用" }}</el-button><el-button link type="warning" @click="resetPassword(row)">重置密码</el-button></template></el-table-column>
        <template #empty><AppEmptyState compact title="暂无疏导师数据" description="调整筛选条件，或新增疏导师账号后再查看。" /></template>
      </el-table>
      <div class="pager"><el-pagination v-model:current-page="page" :page-size="size" :total="total" layout="total, sizes, prev, pager, next" @current-change="loadData" @size-change="handleSizeChange" /></div>
    </AppTableCard>    <el-dialog v-model="createOpen" title="新增疏导师" width="520px">
      <el-form label-width="82px">
        <el-form-item label="用户名" required><el-input v-model="createForm.username" maxlength="50" /></el-form-item>
        <el-form-item label="初始密码" required><el-input v-model="createForm.password" type="password" show-password maxlength="64" /></el-form-item>
        <el-form-item label="昵称"><el-input v-model="createForm.nickname" maxlength="50" /></el-form-item>
        <el-form-item label="手机号"><el-input v-model="createForm.phone" maxlength="20" /></el-form-item>
        <el-form-item label="邮箱"><el-input v-model="createForm.email" maxlength="100" /></el-form-item>
        <el-form-item label="擅长方向" required><el-select v-model="createForm.specialties" multiple collapse-tags style="width:100%" placeholder="请选择擅长方向"><el-option v-for="item in ISSUE_TYPE_OPTIONS" :key="item.value" :label="item.label" :value="item.value" /></el-select></el-form-item>
      </el-form>
      <template #footer><el-button @click="createOpen = false">取消</el-button><el-button type="primary" @click="createCounselor">创建账号</el-button></template>
    </el-dialog>
    <el-dialog v-model="editOpen" title="编辑疏导师资料" width="460px">
      <el-form label-width="82px"><el-form-item label="昵称"><el-input v-model="editForm.nickname" maxlength="50" /></el-form-item><el-form-item label="手机号"><el-input v-model="editForm.phone" maxlength="20" /></el-form-item><el-form-item label="邮箱"><el-input v-model="editForm.email" maxlength="100" /></el-form-item><el-form-item label="擅长方向" required><el-select v-model="editForm.specialties" multiple collapse-tags style="width:100%" placeholder="请选择擅长方向"><el-option v-for="item in ISSUE_TYPE_OPTIONS" :key="item.value" :label="item.label" :value="item.value" /></el-select></el-form-item></el-form>
      <template #footer><el-button @click="editOpen = false">取消</el-button><el-button type="primary" @click="saveEdit">保存</el-button></template>
    </el-dialog>
    <el-dialog v-model="passwordOpen" title="临时密码" width="420px">
      <el-alert title="请将临时密码安全告知疏导师，关闭后不会再次显示。" type="warning" :closable="false" />
      <div class="password-box">{{ temporaryPassword }}</div>
      <template #footer><el-button type="primary" @click="passwordOpen = false">我已记录</el-button></template>
    </el-dialog>
  </div>
</template><style src="./counselor-management.css"></style>
