<script setup lang="ts">
import AppFilterBar from "@/components/common/AppFilterBar.vue";
import AppPageHeader from "@/components/common/AppPageHeader.vue";
import AppTableCard from "@/components/common/AppTableCard.vue";
import AppEmptyState from "@/components/common/AppEmptyState.vue";
import AppStatusBadge from "@/components/common/AppStatusBadge.vue";
import { onMounted, reactive, ref } from "vue";
import { ElMessage, ElMessageBox } from "element-plus";
import { Plus, Refresh, Search } from "@element-plus/icons-vue";
import { createAdminKnowledge, getAdminKnowledge, syncAdminKnowledge, syncAllAdminKnowledge, updateAdminKnowledge, updateAdminKnowledgeStatus } from "@/api/admin";
import type { AdminKnowledge, AdminKnowledgeSyncResult } from "@/api/admin";

const loading = ref(false);
const syncing = ref(false);
const rows = ref<AdminKnowledge[]>([]);
const total = ref(0);
const page = ref(1);
const size = ref(20);
const filters = reactive({ category: "", status: "", keyword: "" });
const dialogOpen = ref(false);
const editingId = ref<number | null>(null);
const form = reactive({ title: "", content: "", category: "", tags: "", source: "" });
function formatTime(value?: string) { return value ? value.replace("T", " ").slice(0, 16) : "—"; }
function statusLabel(status: string) { return { active: "已同步", pending_sync: "待同步", inactive: "已停用" }[status] || status; }
function statusType(status: string): "success" | "warning" | "info" { return status === "active" ? "success" : status === "pending_sync" ? "warning" : "info"; }
async function loadData() {
  loading.value = true;
  try {
    const res = await getAdminKnowledge({ category: filters.category || undefined, status: filters.status || undefined, keyword: filters.keyword || undefined, page: page.value, size: size.value });
    if (res.code === 200 && res.data) { rows.value = res.data.records; total.value = res.data.total; }
  } finally { loading.value = false; }
}
function search() { page.value = 1; loadData(); }
function resetFilters() { filters.category = ""; filters.status = ""; filters.keyword = ""; search(); }
function handleSizeChange(value: number) { size.value = value; page.value = 1; loadData(); }
function openCreate() { editingId.value = null; Object.assign(form, { title: "", content: "", category: "", tags: "", source: "" }); dialogOpen.value = true; }
function openEdit(row: AdminKnowledge) { editingId.value = row.id; Object.assign(form, { title: row.title, content: row.content, category: row.category || "", tags: row.tags || "", source: row.source || "" }); dialogOpen.value = true; }
async function submitForm() {
  if (!form.title.trim() || !form.content.trim()) { ElMessage.warning("请填写标题和知识内容"); return; }
  if (editingId.value) await updateAdminKnowledge(editingId.value, form);
  else await createAdminKnowledge(form);
  ElMessage.success(editingId.value ? "知识已更新，等待同步" : "知识已新增，等待同步"); dialogOpen.value = false; loadData();
}
async function changeStatus(row: AdminKnowledge, status: "active" | "inactive" | "pending_sync") { await ElMessageBox.confirm(`确认将知识状态改为「${statusLabel(status)}」吗？`, "知识状态", { type: "warning" }); await updateAdminKnowledgeStatus(row.id, status); ElMessage.success("状态已更新"); loadData(); }
async function syncOne(row: AdminKnowledge) { syncing.value = true; try { await syncAdminKnowledge(row.id); ElMessage.success("向量同步成功"); loadData(); } finally { syncing.value = false; } }
async function syncAll() { await ElMessageBox.confirm("批量同步可能耗时较长，确认继续吗？", "同步知识库", { type: "warning" }); syncing.value = true; try { const res = await syncAllAdminKnowledge(); if (res.code === 200 && res.data) showSyncResult(res.data); loadData(); } finally { syncing.value = false; } }
function showSyncResult(result: AdminKnowledgeSyncResult) { if (result.failed === 0) ElMessage.success(`同步完成：成功 ${result.success} 条`); else ElMessage.warning(`同步完成：成功 ${result.success} 条，失败 ${result.failed} 条`); }
onMounted(loadData);
</script><template>
  <div class="page">
    <AppPageHeader title="知识库管理" subtitle="维护 AI 检索知识内容，并同步到 Chroma 向量库。"><template #actions><el-button :icon="Refresh" :loading="loading" @click="loadData">刷新</el-button><el-button :icon="Refresh" :loading="syncing" @click="syncAll">批量同步</el-button><el-button type="primary" :icon="Plus" @click="openCreate">新增知识</el-button></template></AppPageHeader>
    <AppFilterBar><div class="filters"><el-input v-model="filters.keyword" clearable placeholder="标题 / 内容 / 标签" style="width:240px" @keyup.enter="search" /><el-input v-model="filters.category" clearable placeholder="分类" style="width:150px" /><el-select v-model="filters.status" clearable placeholder="同步状态" style="width:140px"><el-option label="已同步" value="active" /><el-option label="待同步" value="pending_sync" /><el-option label="已停用" value="inactive" /></el-select><el-button type="primary" :icon="Search" @click="search">查询</el-button><el-button @click="resetFilters">重置</el-button></div></AppFilterBar>    <AppTableCard title="知识条目" description="维护知识内容、版本与向量库同步状态。" :count="total"><el-table v-loading="loading" :data="rows" stripe><el-table-column prop="id" label="ID" width="70" /><el-table-column prop="title" label="标题" min-width="230" show-overflow-tooltip /><el-table-column prop="category" label="分类" width="120"><template #default="{ row }">{{ row.category || "—" }}</template></el-table-column><el-table-column prop="tags" label="标签" min-width="170" show-overflow-tooltip><template #default="{ row }">{{ row.tags || "—" }}</template></el-table-column><el-table-column label="同步状态" width="110"><template #default="{ row }"><AppStatusBadge :tone="statusType(row.status)">{{ statusLabel(row.status) }}</AppStatusBadge></template></el-table-column><el-table-column prop="version" label="版本" width="75" align="center" /><el-table-column label="更新时间" width="160"><template #default="{ row }">{{ formatTime(row.updateTime) }}</template></el-table-column><el-table-column label="操作" width="230" fixed="right"><template #default="{ row }"><el-button link @click="openEdit(row)">编辑</el-button><el-button link type="warning" :loading="syncing" @click="syncOne(row)">同步</el-button><el-button link :type="row.status === 'inactive' ? 'success' : 'danger'" @click="changeStatus(row, row.status === 'inactive' ? 'active' : 'inactive')">{{ row.status === "inactive" ? "启用" : "停用" }}</el-button></template></el-table-column><template #empty><AppEmptyState compact title="暂无知识数据" description="调整关键词、分类或同步状态后再查看，也可以新增知识条目。" /></template></el-table><div class="pager"><el-pagination v-model:current-page="page" :page-size="size" :total="total" layout="total, sizes, prev, pager, next" @current-change="loadData" @size-change="handleSizeChange" /></div></AppTableCard>    <el-dialog v-model="dialogOpen" :title="editingId ? '编辑知识' : '新增知识'" width="760px"><el-form label-width="72px"><div class="form-grid"><el-form-item label="标题"><el-input v-model="form.title" maxlength="200" /></el-form-item><el-form-item label="分类"><el-input v-model="form.category" maxlength="50" /></el-form-item><el-form-item label="标签"><el-input v-model="form.tags" maxlength="255" placeholder="多个标签用逗号分隔" /></el-form-item><el-form-item label="来源"><el-input v-model="form.source" maxlength="100" /></el-form-item></div><el-form-item label="内容"><el-input v-model="form.content" type="textarea" :rows="10" /></el-form-item></el-form><template #footer><el-button @click="dialogOpen = false">取消</el-button><el-button type="primary" @click="submitForm">保存</el-button></template></el-dialog>
  </div>
</template>
<style scoped>
.page{max-width:1440px;margin:0 auto}.page-head{display:flex;justify-content:space-between;align-items:flex-end;margin-bottom:15px}.page-head h2{margin:0}.page-head>div:last-child{display:flex;gap:10px}.filters{display:flex;gap:10px;flex-wrap:wrap}.filter-card{margin-bottom:14px}.pager{display:flex;justify-content:flex-end;padding-top:14px}.form-grid{display:grid;grid-template-columns:repeat(2,1fr);gap:0 18px}@media(max-width:760px){.page-head{flex-direction:column;align-items:flex-start;gap:10px}.form-grid{grid-template-columns:1fr}}
</style>
