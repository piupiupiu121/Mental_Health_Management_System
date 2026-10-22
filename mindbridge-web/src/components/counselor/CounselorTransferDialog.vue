<script setup lang="ts">
import { ref, watch } from "vue";
import { ElMessage } from "element-plus";
import { getCounselorTransferTargets, transferAlertToCounselor } from "@/api/counselor";
import type { CounselorTransferTarget } from "@/api/counselor";
import { issueTypeLabel } from "@/utils/issueType";

const visible = defineModel<boolean>({ default: false });

const props = withDefaults(
  defineProps<{
    alertId?: number;
    userCode?: string;
  }>(),
  { alertId: undefined, userCode: "" },
);

const emit = defineEmits<{ success: [] }>();

const loading = ref(false);
const submitting = ref(false);
const targets = ref<CounselorTransferTarget[]>([]);
const targetId = ref<number>();
const reason = ref("");

async function loadTargets() {
  loading.value = true;
  try {
    const res = await getCounselorTransferTargets();
    if (res.code === 200 && Array.isArray(res.data)) {
      targets.value = res.data;
    }
  } finally {
    loading.value = false;
  }
}

async function submit() {
  if (!props.alertId) return;
  if (!targetId.value) {
    ElMessage.warning("请选择目标疏导师");
    return;
  }
  if (!reason.value.trim()) {
    ElMessage.warning("请填写转介原因");
    return;
  }
  submitting.value = true;
  try {
    await transferAlertToCounselor(props.alertId, targetId.value, reason.value.trim());
    ElMessage.success("案例已转介给目标疏导师");
    visible.value = false;
    emit("success");
  } finally {
    submitting.value = false;
  }
}

watch(
  () => visible.value,
  (open) => {
    if (!open) return;
    targetId.value = undefined;
    reason.value = "";
    loadTargets();
  },
);
</script>

<template>
  <el-dialog v-model="visible" title="转介给其他疏导师" width="520px" destroy-on-close>
    <el-alert
      v-if="userCode"
      :title="`即将转介案例 ${userCode}`"
      type="warning"
      :closable="false"
      show-icon
      class="transfer-alert"
    />
    <el-form label-position="top" v-loading="loading">
      <el-form-item label="目标疏导师" required>
        <el-select v-model="targetId" placeholder="请选择接手的疏导师" style="width: 100%">
          <el-option
            v-for="item in targets"
            :key="item.id"
            :label="`${item.nickname}（当前承接 ${item.activeAlertCount} 例）`"
            :value="item.id"
          >
            <div class="target-option">
              <strong>{{ item.nickname }}</strong>
              <span>{{ item.specialties.length ? item.specialties.map(issueTypeLabel).join('、') : '未配置专长' }}</span>
            </div>
          </el-option>
        </el-select>
      </el-form-item>
      <el-form-item label="转介原因" required>
        <el-input
          v-model="reason"
          type="textarea"
          :rows="4"
          maxlength="500"
          show-word-limit
          placeholder="说明为什么需要转介，以及需要目标疏导师重点关注的内容"
        />
      </el-form-item>
    </el-form>
    <el-alert
      title="转介后该案例将从你的工作台移交给目标疏导师，并向来访者发送系统通知。"
      type="info"
      :closable="false"
    />
    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="submitting" :disabled="!targetId || !reason.trim()" @click="submit">
        确认转介
      </el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.transfer-alert { margin-bottom: 16px; }
.target-option { display: flex; flex-direction: column; gap: 2px; padding: 3px 0; }
.target-option strong { color: var(--mb-text); }
.target-option span { color: var(--mb-text-muted); font-size: 12px; }
</style>
