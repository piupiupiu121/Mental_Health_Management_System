<script setup lang="ts">
import AppFilterBar from "@/components/common/AppFilterBar.vue";
import AppPageHeader from "@/components/common/AppPageHeader.vue";
import AppTableCard from "@/components/common/AppTableCard.vue";
import AppEmptyState from "@/components/common/AppEmptyState.vue";
import AppStatusBadge from "@/components/common/AppStatusBadge.vue";
import { onMounted, reactive, ref } from "vue";
import { ElMessage, ElMessageBox } from "element-plus";
import { Plus, Refresh, Search } from "@element-plus/icons-vue";
import { createAdminAssessmentQuestion, getAdminAssessmentQuestions, updateAdminAssessmentQuestion, updateAdminAssessmentQuestionStatus } from "@/api/admin";
import type { AdminAssessmentQuestion } from "@/api/admin";

const loading = ref(false);
const rows = ref<AdminAssessmentQuestion[]>([]);
const total = ref(0);
const page = ref(1);
const size = ref(20);
const filters = reactive({ scaleType: "", status: undefined as number | undefined, keyword: "" });
const dialogOpen = ref(false);
const editingId = ref<number | null>(null);
const form = reactive({ scaleType: "PHQ-9", questionNo: 1, questionText: "", dimension: "", status: 1, options: [] as Array<{ text: string; value: number }> });

function defaultOptions() { return [{ text: "没有", value: 0 }, { text: "有几天", value: 1 }, { text: "一半以上时间", value: 2 }, { text: "几乎每天", value: 3 }]; }
function formatTime(value?: string) { return value ? value.replace("T", " ").slice(0, 16) : "—"; }
async function loadData() {
  loading.value = true;
  try {
    const res = await getAdminAssessmentQuestions({ scaleType: filters.scaleType || undefined, status: filters.status, keyword: filters.keyword || undefined, page: page.value, size: size.value });
    if (res.code === 200 && res.data) { rows.value = res.data.records; total.value = res.data.total; }
  } finally { loading.value = false; }
}
function search() { page.value = 1; loadData(); }
function resetFilters() { filters.scaleType = ""; filters.status = undefined; filters.keyword = ""; search(); }
function handleSizeChange(value: number) { size.value = value; page.value = 1; loadData(); }
function openCreate() { editingId.value = null; Object.assign(form, { scaleType: "PHQ-9", questionNo: 1, questionText: "", dimension: "", status: 1, options: defaultOptions() }); dialogOpen.value = true; }
function openEdit(row: AdminAssessmentQuestion) { editingId.value = row.id; Object.assign(form, { scaleType: row.scaleType, questionNo: row.questionNo, questionText: row.questionText, dimension: row.dimension || "", status: row.status, options: row.options.length ? row.options.map((item) => ({ ...item })) : defaultOptions() }); dialogOpen.value = true; }
function addOption() { form.options.push({ text: "", value: form.options.length }); }
function removeOption(index: number) { if (form.options.length > 2) form.options.splice(index, 1); }
async function submitForm() {
  if (!form.questionText.trim()) { ElMessage.warning("请填写题目内容"); return; }
  if (form.options.some((item) => !item.text.trim())) { ElMessage.warning("选项内容不能为空"); return; }
  const payload = { scaleType: form.scaleType, questionNo: form.questionNo, questionText: form.questionText, dimension: form.dimension, status: form.status, options: form.options };
  if (editingId.value) await updateAdminAssessmentQuestion(editingId.value, payload);
  else await createAdminAssessmentQuestion(payload);
  ElMessage.success(editingId.value ? "题目已更新" : "题目已新增"); dialogOpen.value = false; loadData();
}
async function changeStatus(row: AdminAssessmentQuestion, status: 0 | 1) { await ElMessageBox.confirm(`确认${status === 1 ? "启用" : "停用"}这道题吗？`, "题目状态", { type: "warning" }); await updateAdminAssessmentQuestionStatus(row.id, status); ElMessage.success("状态已更新"); loadData(); }
onMounted(loadData);
</script><template>
  <div class="page">
    <AppPageHeader title="测评题库" subtitle="维护 PHQ-9、GAD-7 等心理测评题目与计分选项。"><template #actions><el-button type="primary" :icon="Plus" @click="openCreate">新增题目</el-button></template></AppPageHeader>
    <AppFilterBar><div class="filters"><el-select v-model="filters.scaleType" clearable placeholder="量表类型" style="width:150px"><el-option label="PHQ-9" value="PHQ-9" /><el-option label="GAD-7" value="GAD-7" /></el-select><el-select v-model="filters.status" clearable placeholder="状态" style="width:120px"><el-option label="启用" :value="1" /><el-option label="停用" :value="0" /></el-select><el-input v-model="filters.keyword" clearable placeholder="题目 / 维度" style="width:220px" @keyup.enter="search" /><el-button type="primary" :icon="Search" @click="search">查询</el-button><el-button @click="resetFilters">重置</el-button><el-button :icon="Refresh" :loading="loading" @click="loadData">刷新</el-button></div></AppFilterBar>
    <AppTableCard title="题库列表" description="维护量表题目、维度与启用状态。" :count="total"><el-table v-loading="loading" :data="rows" stripe><el-table-column prop="id" label="ID" width="70" /><el-table-column prop="scaleType" label="量表" width="100" /><el-table-column prop="questionNo" label="题号" width="70" /><el-table-column prop="questionText" label="题目" min-width="330" show-overflow-tooltip /><el-table-column prop="dimension" label="维度" width="130"><template #default="{ row }">{{ row.dimension || "—" }}</template></el-table-column><el-table-column label="状态" width="90"><template #default="{ row }"><AppStatusBadge :tone="row.status === 1 ? 'success' : 'neutral'">{{ row.status === 1 ? "启用" : "停用" }}</AppStatusBadge></template></el-table-column><el-table-column label="创建时间" width="160"><template #default="{ row }">{{ formatTime(row.createTime) }}</template></el-table-column><el-table-column label="操作" width="150" fixed="right"><template #default="{ row }"><el-button link @click="openEdit(row)">编辑</el-button><el-button link :type="row.status === 1 ? 'danger' : 'success'" @click="changeStatus(row, row.status === 1 ? 0 : 1)">{{ row.status === 1 ? "停用" : "启用" }}</el-button></template></el-table-column><template #empty><AppEmptyState compact title="暂无题目数据" description="调整量表类型、状态或关键词后再查看，也可以直接新增题目。" /></template></el-table><div class="pager"><el-pagination v-model:current-page="page" :page-size="size" :total="total" layout="total, sizes, prev, pager, next" @current-change="loadData" @size-change="handleSizeChange" /></div></AppTableCard>
    <el-dialog v-model="dialogOpen" :title="editingId ? '编辑题目' : '新增题目'" width="720px"><el-form label-width="82px"><div class="form-grid"><el-form-item label="量表"><el-select v-model="form.scaleType" style="width:100%"><el-option label="PHQ-9" value="PHQ-9" /><el-option label="GAD-7" value="GAD-7" /></el-select></el-form-item><el-form-item label="题号"><el-input-number v-model="form.questionNo" :min="1" :max="99" /></el-form-item><el-form-item label="维度"><el-input v-model="form.dimension" maxlength="50" /></el-form-item><el-form-item label="状态"><el-switch v-model="form.status" :active-value="1" :inactive-value="0" active-text="启用" inactive-text="停用" /></el-form-item></div><el-form-item label="题目"><el-input v-model="form.questionText" type="textarea" :rows="3" maxlength="500" show-word-limit /></el-form-item><el-form-item label="选项"><div class="option-list"><div v-for="(option, index) in form.options" :key="index" class="option-row"><el-input v-model="option.text" placeholder="选项文本" /><el-input-number v-model="option.value" :min="0" :max="10" /><el-button link type="danger" @click="removeOption(index)">删除</el-button></div><el-button link type="primary" :icon="Plus" @click="addOption">添加选项</el-button></div></el-form-item></el-form><template #footer><el-button @click="dialogOpen = false">取消</el-button><el-button type="primary" @click="submitForm">保存</el-button></template></el-dialog>
  </div>
</template><style scoped>
.page{max-width:1440px;margin:0 auto}.page-head{display:flex;justify-content:space-between;align-items:flex-end;margin-bottom:15px}.page-head h2{margin:0}.filters{display:flex;gap:10px;flex-wrap:wrap}.filter-card{margin-bottom:14px}.pager{display:flex;justify-content:flex-end;padding-top:14px}.form-grid{display:grid;grid-template-columns:repeat(2,1fr);gap:0 18px}.option-list{width:100%}.option-row{display:grid;grid-template-columns:1fr 130px 60px;gap:8px;margin-bottom:8px}@media(max-width:760px){.form-grid{grid-template-columns:1fr}.option-row{grid-template-columns:1fr}.page-head{flex-direction:column;align-items:flex-start;gap:10px}}
</style>