<script setup lang="ts">
import { computed, onMounted, reactive, ref } from "vue";
import {
  Bell,
  Calendar,
  CircleCheck,
  CloseBold,
  Plus,
  Refresh,
  Setting,
} from "@element-plus/icons-vue";
import { ElMessage, ElMessageBox } from "element-plus";
import AppButton from "@/components/common/AppButton.vue";
import AppEmptyState from "@/components/common/AppEmptyState.vue";
import AppPageHeader from "@/components/common/AppPageHeader.vue";
import AppStatusBadge from "@/components/common/AppStatusBadge.vue";
import CommunicationDrawer from "@/components/communication/CommunicationDrawer.vue";
import { requestAppointmentCall } from "@/utils/appointmentCall";
import {
  cancelAppointmentByCounselor,
  completeAppointment,
  confirmAppointment,
  getAppointmentNotifications,
  getAppointmentUnreadCount,
  getCounselorAppointments,
  getCounselorProfile,
  getCounselorSchedule,
  markAllAppointmentNotificationsRead,
  markAppointmentNotificationRead,
  saveCounselorSchedule,
  updateCounselorProfile,
  type AppointmentNotification,
  type AppointmentRecord,
  type AppointmentStatus,
  type ConsultationType,
  type CounselorScheduleItem,
} from "@/api/appointment";

type AppointmentFilter = "all" | AppointmentStatus;
type BadgeTone = "neutral" | "info" | "primary" | "success" | "warning" | "danger";

interface ScheduleEditorItem {
  weekday: number;
  startTime: string;
  endTime: string;
  enabled: boolean;
}

const appointments = ref<AppointmentRecord[]>([]);
const loading = ref(false);
const loadError = ref(false);
const statusFilter = ref<AppointmentFilter>("pending");

const notifications = ref<AppointmentNotification[]>([]);
const notificationUnread = ref(0);
const notificationVisible = ref(false);
const communicationVisible = ref(false);
const communicationAppointmentId = ref<number>();
const communicationPeerName = ref("");
const communicationCanSend = ref(false);

const settingsVisible = ref(false);
const settingsLoading = ref(false);
const savingSettings = ref(false);
const profileForm = reactive({
  specialties: "",
  introduction: "",
  experienceYears: 0,
  consultationModes: ["text", "voice", "video"] as ConsultationType[],
});
const scheduleItems = ref<ScheduleEditorItem[]>([]);

const weekdays = [
  { value: 1, label: "星期一" },
  { value: 2, label: "星期二" },
  { value: 3, label: "星期三" },
  { value: 4, label: "星期四" },
  { value: 5, label: "星期五" },
  { value: 6, label: "星期六" },
  { value: 7, label: "星期日" },
];

const statusMeta: Record<AppointmentStatus, { label: string; tone: BadgeTone }> = {
  pending: { label: "待确认", tone: "warning" },
  confirmed: { label: "已确认", tone: "success" },
  completed: { label: "已完成", tone: "info" },
  cancelled: { label: "已取消", tone: "neutral" },
};

const consultationLabels: Record<ConsultationType, string> = {
  text: "文字沟通",
  voice: "语音沟通",
  video: "视频沟通",
};

const filterOptions: Array<{ value: AppointmentFilter; label: string }> = [
  { value: "pending", label: "待确认" },
  { value: "confirmed", label: "已确认" },
  { value: "completed", label: "已完成" },
  { value: "cancelled", label: "已取消" },
  { value: "all", label: "全部" },
];

const filteredAppointments = computed(() => {
  if (statusFilter.value === "all") return appointments.value;
  return appointments.value.filter((item) => item.status === statusFilter.value);
});

const pendingCount = computed(
  () => appointments.value.filter((item) => item.status === "pending").length,
);
const confirmedCount = computed(
  () => appointments.value.filter((item) => item.status === "confirmed").length,
);
const completedCount = computed(
  () => appointments.value.filter((item) => item.status === "completed").length,
);

function formatDate(value: string) {
  const date = new Date(`${value}T00:00:00`);
  if (Number.isNaN(date.getTime())) return value;
  return date.toLocaleDateString("zh-CN", {
    month: "long",
    day: "numeric",
    weekday: "short",
  });
}

function formatTime(value: string) {
  return value?.slice(0, 5) || "";
}

function weekdayLabel(value: number) {
  return weekdays.find((item) => item.value === value)?.label || "未设置";
}

function statusOf(item: AppointmentRecord) {
  return statusMeta[item.status] || statusMeta.pending;
}

async function loadData() {
  loading.value = true;
  loadError.value = false;
  try {
    const res = await getCounselorAppointments();
    appointments.value = res.data || [];
  } catch {
    loadError.value = true;
  } finally {
    loading.value = false;
  }
}

async function loadNotificationUnread() {
  try {
    const res = await getAppointmentUnreadCount();
    notificationUnread.value = res.data?.count || 0;
  } catch {
    notificationUnread.value = 0;
  }
}

async function loadNotifications() {
  try {
    const res = await getAppointmentNotifications();
    notifications.value = res.data || [];
  } catch {
    notifications.value = [];
  }
}

async function markOneNotification(item: AppointmentNotification) {
  if (!item.isRead) {
    try {
      await markAppointmentNotificationRead(item.id);
      await Promise.all([loadNotifications(), loadNotificationUnread()]);
    } catch {
      // 拦截器已提示
    }
  }
}

async function markAllNotifications() {
  try {
    await markAllAppointmentNotificationsRead();
    await Promise.all([loadNotifications(), loadNotificationUnread()]);
  } catch {
    // 拦截器已提示
  }
}

function openNotifications() {
  loadNotifications();
}

function addScheduleItem() {
  scheduleItems.value.push({
    weekday: 1,
    startTime: "09:00",
    endTime: "12:00",
    enabled: true,
  });
}

function removeScheduleItem(index: number) {
  scheduleItems.value.splice(index, 1);
}

async function openSettings() {
  settingsVisible.value = true;
  settingsLoading.value = true;
  try {
    const [profileRes, scheduleRes] = await Promise.all([
      getCounselorProfile(),
      getCounselorSchedule(),
    ]);
    const profile = profileRes.data;
    profileForm.specialties = (profile.specialties || []).join(",");
    profileForm.introduction = profile.introduction || "";
    profileForm.experienceYears = profile.experienceYears || 0;
    profileForm.consultationModes = profile.consultationModes?.length
      ? profile.consultationModes
      : ["text", "voice", "video"];
    scheduleItems.value = (scheduleRes.data || []).map((item: CounselorScheduleItem) => ({
      weekday: item.weekday,
      startTime: formatTime(item.startTime),
      endTime: formatTime(item.endTime),
      enabled: item.enabled,
    }));
  } catch {
    scheduleItems.value = [];
  } finally {
    settingsLoading.value = false;
  }
}

async function saveSettings() {
  if (profileForm.consultationModes.length === 0) {
    ElMessage.warning("请至少选择一种咨询方式");
    return;
  }
  const invalidItem = scheduleItems.value.find(
    (item) => !item.startTime || !item.endTime || item.startTime >= item.endTime,
  );
  if (invalidItem) {
    ElMessage.warning(`${weekdayLabel(invalidItem.weekday)}的排班时间不正确`);
    return;
  }
  savingSettings.value = true;
  try {
    await updateCounselorProfile({
      specialties: profileForm.specialties.trim(),
      introduction: profileForm.introduction.trim(),
      experienceYears: Number(profileForm.experienceYears) || 0,
      consultationModes: profileForm.consultationModes.join(","),
    });
    await saveCounselorSchedule(
      scheduleItems.value.map((item) => ({
        weekday: item.weekday,
        startTime: item.startTime,
        endTime: item.endTime,
        enabled: item.enabled,
      })),
    );
    ElMessage.success("资料与排班已保存");
    settingsVisible.value = false;
    await loadData();
  } catch {
    // 请求错误已由统一拦截器提示
  } finally {
    savingSettings.value = false;
  }
}

async function confirmItem(item: AppointmentRecord) {
  try {
    await ElMessageBox.confirm(
      `确认接受${item.userName}在 ${formatDate(item.appointmentDate)} ${formatTime(item.startTime)} 的预约吗？`,
      "确认预约",
      { confirmButtonText: "确认预约", cancelButtonText: "稍后处理", type: "info" },
    );
    await confirmAppointment(item.id);
    ElMessage.success("预约已确认");
    await Promise.all([loadData(), loadNotificationUnread()]);
  } catch {
    // 用户取消或请求错误已由统一拦截器处理
  }
}

async function completeItem(item: AppointmentRecord) {
  try {
    await ElMessageBox.confirm("确认该次心理疏导已经完成吗？", "标记完成", {
      confirmButtonText: "标记完成",
      cancelButtonText: "取消",
      type: "success",
    });
    await completeAppointment(item.id);
    ElMessage.success("预约已标记完成");
    await Promise.all([loadData(), loadNotificationUnread()]);
  } catch {
    // 用户取消或请求错误已由统一拦截器处理
  }
}

function openAppointmentCommunication(item: AppointmentRecord) {
  communicationAppointmentId.value = item.id;
  communicationPeerName.value = item.userName || "来访者";
  communicationCanSend.value = item.status === "confirmed";
  communicationVisible.value = true;
}

function startAppointmentCall(item: AppointmentRecord) {
  if (item.consultationType !== "voice" && item.consultationType !== "video") return;
  requestAppointmentCall({
    appointmentId: item.id,
    mode: item.consultationType,
    peerName: item.userName || "来访者",
    topic: item.topic,
  });
}

async function cancelItem(item: AppointmentRecord) {
  try {
    const result = await ElMessageBox.prompt(
      "请填写取消原因，来访者会在预约记录中看到。",
      "取消预约",
      {
        confirmButtonText: "确定取消",
        cancelButtonText: "暂不取消",
        inputPlaceholder: "例如：临时有紧急工作安排",
        inputValidator: (value) => Boolean(value?.trim()) || "请填写取消原因",
        type: "warning",
      },
    );
    await cancelAppointmentByCounselor(item.id, result.value);
    ElMessage.success("预约已取消");
    await Promise.all([loadData(), loadNotificationUnread()]);
  } catch {
    // 用户取消或请求错误已由统一拦截器处理
  }
}

onMounted(() => {
  loadData();
  loadNotificationUnread();
});
</script>

<template>
  <div class="counselor-appointment-page">
    <AppPageHeader
      title="预约管理"
      subtitle="处理来访者提交的心理疏导预约，维护个人资料与每周可预约排班。"
    >
      <template #actions>
        <el-popover
          v-model:visible="notificationVisible"
          placement="bottom-end"
          :width="350"
          trigger="click"
          @show="openNotifications"
        >
          <template #reference>
            <button type="button" class="notification-trigger" aria-label="查看预约通知">
              <el-badge :value="notificationUnread" :hidden="notificationUnread === 0" :max="99">
                <el-icon :size="18"><Bell /></el-icon>
              </el-badge>
            </button>
          </template>
          <div class="notification-panel">
            <div class="notification-panel-head">
              <strong>预约通知</strong>
              <button v-if="notificationUnread > 0" type="button" @click="markAllNotifications">全部已读</button>
            </div>
            <div v-if="notifications.length === 0" class="notification-empty">暂无预约通知</div>
            <div v-else class="notification-list">
              <button
                v-for="item in notifications"
                :key="item.id"
                type="button"
                :class="['notification-item', { unread: !item.isRead }]"
                @click="markOneNotification(item)"
              >
                <span class="notification-dot" />
                <span class="notification-copy">
                  <strong>{{ item.title }}</strong>
                  <span>{{ item.content }}</span>
                  <small>{{ new Date(item.createTime).toLocaleString("zh-CN") }}</small>
                </span>
              </button>
            </div>
          </div>
        </el-popover>
        <AppButton variant="secondary" @click="openSettings">
          <template #prefix><el-icon><Setting /></el-icon></template>
          资料与排班
        </AppButton>
        <AppButton variant="secondary" :loading="loading" @click="loadData">
          <template #prefix><el-icon><Refresh /></el-icon></template>
          刷新
        </AppButton>
      </template>
    </AppPageHeader>

    <section class="appointment-stats">
      <article>
        <span>待确认</span>
        <strong>{{ pendingCount }}</strong>
      </article>
      <article>
        <span>已确认</span>
        <strong>{{ confirmedCount }}</strong>
      </article>
      <article>
        <span>已完成</span>
        <strong>{{ completedCount }}</strong>
      </article>
      <article>
        <span>全部预约</span>
        <strong>{{ appointments.length }}</strong>
      </article>
    </section>

    <section class="appointment-panel">
      <div class="panel-heading">
        <div>
          <h2>预约列表</h2>
          <p>按状态查看来访者的预约申请。</p>
        </div>
        <div class="filter-group" role="tablist" aria-label="预约状态筛选">
          <button
            v-for="option in filterOptions"
            :key="option.value"
            type="button"
            :class="{ active: statusFilter === option.value }"
            @click="statusFilter = option.value"
          >
            {{ option.label }}
          </button>
        </div>
      </div>

      <AppEmptyState
        v-if="loadError"
        variant="error"
        title="预约列表加载失败"
        description="请确认后端服务已启动后重新加载。"
      >
        <template #actions>
          <AppButton variant="secondary" @click="loadData">重新加载</AppButton>
        </template>
      </AppEmptyState>

      <AppEmptyState
        v-else-if="!loading && filteredAppointments.length === 0"
        :title="statusFilter === 'pending' ? '暂无待确认预约' : '暂无匹配的预约记录'"
        description="新的来访者预约提交后会显示在这里。"
        compact
      />

      <div v-else class="appointment-list">
        <article v-for="item in filteredAppointments" :key="item.id" class="appointment-card">
          <div class="appointment-time">
            <el-icon><Calendar /></el-icon>
            <strong>{{ formatDate(item.appointmentDate) }}</strong>
            <span>{{ formatTime(item.startTime) }} - {{ formatTime(item.endTime) }}</span>
          </div>

          <div class="appointment-content">
            <div class="appointment-title-row">
              <div>
                <h3>{{ item.topic }}</h3>
                <p>来访者：{{ item.userName }} · {{ consultationLabels[item.consultationType] || "心理疏导" }}</p>
              </div>
              <AppStatusBadge :label="statusOf(item).label" :tone="statusOf(item).tone" />
            </div>

            <dl class="appointment-detail-grid">
              <div>
                <dt>联系方式偏好</dt>
                <dd>{{ item.contactPreference || "未填写" }}</dd>
              </div>
              <div>
                <dt>提交时间</dt>
                <dd>{{ new Date(item.createTime).toLocaleString("zh-CN") }}</dd>
              </div>
              <div v-if="item.userNote" class="full-row">
                <dt>来访者说明</dt>
                <dd>{{ item.userNote }}</dd>
              </div>
              <div v-if="item.counselorNote" class="full-row">
                <dt>疏导师备注</dt>
                <dd>{{ item.counselorNote }}</dd>
              </div>
            </dl>

            <div v-if="item.status === 'pending' || item.status === 'confirmed' || item.status === 'completed'" class="appointment-actions">
              <AppButton v-if="item.status === 'pending'" variant="primary" @click="confirmItem(item)">
                <template #prefix><el-icon><CircleCheck /></el-icon></template>
                确认预约
              </AppButton>
              <AppButton v-if="item.status === 'confirmed'" variant="primary" @click="completeItem(item)">
                <template #prefix><el-icon><CircleCheck /></el-icon></template>
                标记完成
              </AppButton>
              <AppButton
                v-if="item.status === 'confirmed' || item.status === 'completed'"
                variant="secondary"
                @click="openAppointmentCommunication(item)"
              >
                进入沟通
              </AppButton>
              <AppButton
                v-if="item.status === 'confirmed' && item.consultationType !== 'text'"
                variant="primary"
                @click="startAppointmentCall(item)"
              >
                {{ item.consultationType === "video" ? "视频通话" : "语音通话" }}
              </AppButton>
              <AppButton v-if="item.status === 'pending' || item.status === 'confirmed'" variant="text" @click="cancelItem(item)">
                <template #prefix><el-icon><CloseBold /></el-icon></template>
                取消预约
              </AppButton>
            </div>
          </div>
        </article>
      </div>
    </section>

    <el-dialog
      v-model="settingsVisible"
      title="资料与排班设置"
      width="760px"
      class="settings-dialog"
      destroy-on-close
    >
      <div v-loading="settingsLoading" class="settings-body">
        <section class="settings-section">
          <div class="settings-section-head">
            <div>
              <span class="section-index">01</span>
              <h3>展示资料</h3>
            </div>
            <p>这些信息会展示在来访者的预约页面。</p>
          </div>
          <el-form label-position="top">
            <div class="settings-grid">
              <el-form-item label="擅长方向">
                <el-input
                  v-model="profileForm.specialties"
                  placeholder="例如：情绪压力,焦虑调节,人际关系"
                  maxlength="255"
                />
              </el-form-item>
              <el-form-item label="从业年限">
                <el-input-number v-model="profileForm.experienceYears" :min="0" :max="60" style="width: 100%" />
              </el-form-item>
            </div>
            <el-form-item label="支持的咨询方式">
              <el-checkbox-group v-model="profileForm.consultationModes" class="mode-checkboxes">
                <el-checkbox value="text">文字沟通</el-checkbox>
                <el-checkbox value="voice">语音沟通</el-checkbox>
                <el-checkbox value="video">视频沟通</el-checkbox>
              </el-checkbox-group>
            </el-form-item>
            <el-form-item label="个人简介">
              <el-input
                v-model="profileForm.introduction"
                type="textarea"
                :rows="3"
                maxlength="1000"
                show-word-limit
                placeholder="介绍你的咨询风格、关注领域和陪伴方式"
              />
            </el-form-item>
          </el-form>
        </section>

        <section class="settings-section">
          <div class="settings-section-head">
            <div>
              <span class="section-index">02</span>
              <h3>每周排班</h3>
            </div>
            <p>系统会按每小时的开始时间生成 50 分钟预约时段。</p>
          </div>

          <div v-if="scheduleItems.length === 0" class="schedule-empty">
            暂未设置可预约时间，来访者将无法提交预约。
          </div>
          <div v-else class="schedule-list">
            <div v-for="(item, index) in scheduleItems" :key="index" class="schedule-row">
              <el-select v-model="item.weekday" style="width: 112px">
                <el-option v-for="day in weekdays" :key="day.value" :label="day.label" :value="day.value" />
              </el-select>
              <el-time-select
                v-model="item.startTime"
                start="08:00"
                step="00:30"
                end="20:00"
                placeholder="开始时间"
                style="width: 125px"
              />
              <span class="schedule-separator">至</span>
              <el-time-select
                v-model="item.endTime"
                start="08:30"
                step="00:30"
                end="21:00"
                placeholder="结束时间"
                style="width: 125px"
              />
              <el-switch v-model="item.enabled" inline-prompt active-text="启用" inactive-text="停用" />
              <AppButton variant="ghost" size="sm" @click="removeScheduleItem(index)">删除</AppButton>
            </div>
          </div>

          <AppButton variant="secondary" class="add-schedule-button" @click="addScheduleItem">
            <template #prefix><el-icon><Plus /></el-icon></template>
            添加排班时段
          </AppButton>
        </section>
      </div>

      <template #footer>
        <div class="dialog-footer">
          <AppButton variant="secondary" @click="settingsVisible = false">取消</AppButton>
          <AppButton variant="primary" :loading="savingSettings" @click="saveSettings">
            保存设置
          </AppButton>
        </div>
      </template>
    </el-dialog>
    <CommunicationDrawer
      v-model="communicationVisible"
      :appointment-id="communicationAppointmentId"
      :peer-name="communicationPeerName"
      role="counselor"
      :can-send="communicationCanSend"
    />
  </div>
</template>

<style scoped>
.counselor-appointment-page {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.notification-trigger {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 34px;
  height: 34px;
  border: 1px solid var(--mb-border-strong);
  border-radius: 3px;
  color: var(--mb-text-secondary);
  background: transparent;
  cursor: pointer;
}

.notification-trigger:hover {
  color: var(--mb-text);
  background: var(--mb-surface-muted);
}

.notification-panel-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 9px;
  border-bottom: 1px solid var(--mb-border);
}

.notification-panel-head strong {
  color: var(--mb-text);
  font-size: 13px;
}

.notification-panel-head button {
  border: 0;
  color: var(--mb-primary);
  background: transparent;
  font-family: inherit;
  font-size: 11px;
  cursor: pointer;
}

.notification-empty {
  padding: 24px 0;
  color: var(--mb-text-muted);
  font-size: 12px;
  text-align: center;
}

.notification-item {
  display: flex;
  align-items: flex-start;
  gap: 9px;
  width: 100%;
  padding: 11px 2px;
  border: 0;
  border-bottom: 1px solid var(--mb-border);
  color: inherit;
  background: transparent;
  text-align: left;
  cursor: pointer;
}

.notification-item:last-child {
  border-bottom: 0;
}

.notification-item.unread {
  background: linear-gradient(90deg, rgba(36, 91, 82, 0.06), transparent);
}

.notification-dot {
  width: 6px;
  height: 6px;
  margin-top: 5px;
  flex: 0 0 auto;
  border-radius: 50%;
  background: var(--mb-border-strong);
}

.notification-item.unread .notification-dot {
  background: var(--mb-primary);
}

.notification-copy {
  display: flex;
  flex-direction: column;
  gap: 3px;
  min-width: 0;
}

.notification-copy strong {
  color: var(--mb-text);
  font-size: 12px;
}

.notification-copy span {
  color: var(--mb-text-secondary);
  font-size: 12px;
  line-height: 1.55;
}

.notification-copy small {
  color: var(--mb-text-muted);
  font-size: 10px;
}

.appointment-stats {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  border: 1px solid var(--mb-border);
  border-radius: var(--mb-radius-lg);
  background: var(--mb-card);
}

.appointment-stats article {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  padding: 15px 18px;
  border-right: 1px solid var(--mb-border);
}

.appointment-stats article:last-child {
  border-right: 0;
}

.appointment-stats span {
  color: var(--mb-text-muted);
  font-size: 12px;
}

.appointment-stats strong {
  color: var(--mb-primary);
  font-size: 24px;
  font-weight: 600;
}

.appointment-panel {
  padding: 20px;
  border: 1px solid var(--mb-border);
  border-radius: var(--mb-radius-lg);
  background: var(--mb-card);
}

.panel-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 18px;
  margin-bottom: 16px;
}

.panel-heading h2 {
  color: var(--mb-text);
  font-size: 17px;
  font-weight: 600;
}

.panel-heading p {
  margin-top: 4px;
  color: var(--mb-text-muted);
  font-size: 12px;
}

.filter-group {
  display: inline-flex;
  gap: 2px;
  padding: 3px;
  border-radius: var(--mb-radius);
  background: var(--mb-surface-muted);
}

.filter-group button {
  height: 28px;
  padding: 0 10px;
  border: 0;
  border-radius: 3px;
  color: var(--mb-text-muted);
  background: transparent;
  font-family: inherit;
  font-size: 12px;
  cursor: pointer;
}

.filter-group button.active {
  color: var(--mb-text);
  background: var(--mb-card);
  box-shadow: 0 0 0 1px var(--mb-border);
}

.appointment-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.appointment-card {
  display: grid;
  grid-template-columns: 170px minmax(0, 1fr);
  gap: 18px;
  padding: 16px;
  border: 1px solid var(--mb-border);
  border-radius: var(--mb-radius);
  background: #fffefa;
}

.appointment-time {
  display: grid;
  grid-template-columns: auto 1fr;
  align-content: start;
  gap: 5px 8px;
  padding-right: 18px;
  border-right: 1px solid var(--mb-border);
}

.appointment-time .el-icon {
  grid-row: span 2;
  margin-top: 2px;
  color: var(--mb-primary);
}

.appointment-time strong {
  color: var(--mb-text);
  font-size: 13px;
  font-weight: 600;
}

.appointment-time span {
  color: var(--mb-text-muted);
  font-size: 12px;
}

.appointment-title-row {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
}

.appointment-title-row h3 {
  color: var(--mb-text);
  font-size: 14px;
  font-weight: 600;
}

.appointment-title-row p {
  margin-top: 4px;
  color: var(--mb-text-muted);
  font-size: 12px;
}

.appointment-detail-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px 20px;
  margin-top: 14px;
}

.appointment-detail-grid div {
  min-width: 0;
}

.appointment-detail-grid dt {
  color: var(--mb-text-muted);
  font-size: 11px;
}

.appointment-detail-grid dd {
  margin-top: 3px;
  color: var(--mb-text-secondary);
  font-size: 12px;
  line-height: 1.55;
  overflow-wrap: anywhere;
}

.appointment-detail-grid .full-row {
  grid-column: 1 / -1;
  padding-top: 9px;
  border-top: 1px solid var(--mb-border);
}

.appointment-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 14px;
  padding-top: 12px;
  border-top: 1px solid var(--mb-border);
}

.settings-body {
  display: flex;
  flex-direction: column;
  gap: 18px;
  min-height: 220px;
}

.settings-section {
  padding: 16px;
  border: 1px solid var(--mb-border);
  border-radius: var(--mb-radius);
}

.settings-section-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 18px;
  margin-bottom: 14px;
}

.settings-section-head > div {
  display: flex;
  align-items: center;
  gap: 8px;
}

.settings-section-head h3 {
  color: var(--mb-text);
  font-size: 14px;
  font-weight: 600;
}

.settings-section-head p {
  max-width: 330px;
  color: var(--mb-text-muted);
  font-size: 11px;
  line-height: 1.55;
  text-align: right;
}

.section-index {
  color: var(--mb-primary);
  font-size: 10px;
  font-weight: 650;
  letter-spacing: 0.08em;
}

.settings-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 160px;
  gap: 14px;
}

.mode-checkboxes {
  display: flex;
  flex-wrap: wrap;
  gap: 4px 14px;
}

.schedule-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.schedule-row {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px;
  border-radius: var(--mb-radius);
  background: var(--mb-surface-muted);
}

.schedule-separator {
  color: var(--mb-text-muted);
  font-size: 12px;
}

.schedule-empty {
  padding: 18px;
  border: 1px dashed var(--mb-border-strong);
  border-radius: var(--mb-radius);
  color: var(--mb-text-muted);
  font-size: 12px;
  text-align: center;
}

.add-schedule-button {
  margin-top: 10px;
}

.dialog-footer {
  display: flex;
  justify-content: flex-end;
  gap: 6px;
}

@media (max-width: 900px) {
  .appointment-stats {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .appointment-stats article:nth-child(2) {
    border-right: 0;
  }

  .appointment-stats article:nth-child(-n + 2) {
    border-bottom: 1px solid var(--mb-border);
  }
}

@media (max-width: 680px) {
  .panel-heading,
  .settings-section-head {
    align-items: stretch;
    flex-direction: column;
  }

  .settings-section-head p {
    text-align: left;
  }

  .filter-group {
    overflow-x: auto;
  }

  .appointment-card {
    grid-template-columns: 1fr;
    gap: 12px;
  }

  .appointment-time {
    padding-right: 0;
    padding-bottom: 10px;
    border-right: 0;
    border-bottom: 1px solid var(--mb-border);
  }

  .appointment-detail-grid,
  .settings-grid {
    grid-template-columns: 1fr;
  }

  .appointment-detail-grid .full-row {
    grid-column: 1;
  }

  .schedule-row {
    flex-wrap: wrap;
  }

  :deep(.settings-dialog) {
    width: calc(100vw - 28px) !important;
  }
}
</style>
