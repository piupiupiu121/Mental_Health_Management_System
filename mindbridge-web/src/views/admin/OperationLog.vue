<script setup lang="ts">
import AppFilterBar from "@/components/common/AppFilterBar.vue";
import AppPageHeader from "@/components/common/AppPageHeader.vue";
import AppTableCard from "@/components/common/AppTableCard.vue";
import AppEmptyState from "@/components/common/AppEmptyState.vue";
import AppStatusBadge from "@/components/common/AppStatusBadge.vue";
import { onMounted, reactive, ref } from "vue";
import { Refresh, Search } from "@element-plus/icons-vue";
import { getAdminOperationLogs } from "@/api/admin";
import type { AdminOperationLog } from "@/api/admin";

const loading = ref(false);
const rows = ref<AdminOperationLog[]>([]);
const total = ref(0);
const page = ref(1);
const size = ref(20);
const dateRange = ref<[string, string] | null>(null);
const filters = reactive({ module: "", action: "" });
const modules = ["账号管理", "疏导师管理", "预警监管", "内容管理", "运营报表", "系统配置"];

function formatTime(value?: string) { return value ? value.replace("T", " ").slice(0, 19) : "—"; }
async function loadData() {
  loading.value = true;
  try {
    const res = await getAdminOperationLogs({ module: filters.module || undefined, action: filters.action || undefined, startDate: dateRange.value?.[0], endDate: dateRange.value?.[1], page: page.value, size: size.value });
    if (res.code === 200 && res.data) { rows.value = res.data.records; total.value = res.data.total; }
  } finally { loading.value = false; }
}
function search() { page.value = 1; loadData(); }
function resetFilters() { filters.module = ""; filters.action = ""; dateRange.value = null; search(); }
function handleSizeChange(value: number) { size.value = value; page.value = 1; loadData(); }
onMounted(loadData);
</script><template>
  <div class="page">
    <AppPageHeader title="操作日志" subtitle="记录管理员关键操作，便于审计与追责。"><template #actions><el-button :icon="Refresh" :loading="loading" @click="loadData">刷新</el-button></template></AppPageHeader>
    <AppFilterBar><div class="filters"><el-select v-model="filters.module" clearable placeholder="全部模块" style="width:150px"><el-option v-for="item in modules" :key="item" :label="item" :value="item" /></el-select><el-input v-model="filters.action" clearable placeholder="操作动作" style="width:160px" /><el-date-picker v-model="dateRange" type="daterange" value-format="YYYY-MM-DD" start-placeholder="开始日期" end-placeholder="结束日期" style="width:250px" /><el-button type="primary" :icon="Search" @click="search">查询</el-button><el-button @click="resetFilters">重置</el-button></div></AppFilterBar>
    <AppTableCard title="操作记录" description="关键管理动作按时间倒序排列，便于审计与追踪。" :count="total"><el-table v-loading="loading" :data="rows" stripe><el-table-column label="时间" width="170"><template #default="{ row }">{{ formatTime(row.createTime) }}</template></el-table-column><el-table-column prop="adminName" label="管理员" width="120" /><el-table-column prop="module" label="模块" width="120" /><el-table-column prop="action" label="动作" width="120" /><el-table-column prop="summary" label="操作摘要" min-width="300" show-overflow-tooltip /><el-table-column prop="ip" label="IP" width="140" /><el-table-column label="结果" width="90"><template #default="{ row }"><AppStatusBadge :tone="row.success === 1 ? 'success' : 'danger'">{{ row.success === 1 ? "成功" : "失败" }}</AppStatusBadge></template></el-table-column><template #empty><AppEmptyState compact title="暂无操作日志" description="调整模块、动作或时间范围后再查看。" /></template></el-table><div class="pager"><el-pagination v-model:current-page="page" :page-size="size" :total="total" layout="total, sizes, prev, pager, next" @current-change="loadData" @size-change="handleSizeChange" /></div></AppTableCard>
  </div>
</template>
<style scoped>
.page-head{display:flex;justify-content:space-between;align-items:flex-end;margin-bottom:15px}.page-head h2{margin:0}.filter-card{margin-bottom:14px}.filters{display:flex;gap:10px;flex-wrap:wrap}.pager{display:flex;justify-content:flex-end;padding-top:14px}
</style>
