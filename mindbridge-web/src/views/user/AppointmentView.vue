<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from "vue";
import {
  Calendar,
  ChatDotRound,
  Bell,
  CircleCheck,
  Clock,
  Phone,
  Refresh,
  VideoCamera,
  WarningFilled,
} from "@element-plus/icons-vue";
import { ElMessage, ElMessageBox } from "element-plus";
import AppButton from "@/components/common/AppButton.vue";
import AppEmptyState from "@/components/common/AppEmptyState.vue";
import AppPageHeader from "@/components/common/AppPageHeader.vue";
import AppStatusBadge from "@/components/common/AppStatusBadge.vue";
import CommunicationDrawer from "@/components/communication/CommunicationDrawer.vue";
import { requestAppointmentCall } from "@/utils/appointmentCall";
import {
  cancelAppointment,
  createAppointment,
  getAppointmentCounselors,
  getAppointmentNotifications,
  getAppointmentUnreadCount,
  getAvailableSlots,
  getMyAppointments,
  markAllAppointmentNotificationsRead,
  markAppointmentNotificationRead,
  type AppointmentCounselor,
  type AppointmentNotification,
  type AppointmentRecord,
  type AppointmentStatus,
  type AvailableSlot,
  type ConsultationType,
} from "@/api/appointment";

type AppointmentFilter = "upcoming" | "all" | AppointmentStatus;
type BadgeTone = "neutral" | "info" | "primary" | "success" | "warning" | "danger";

const counselors = ref<AppointmentCounselor[]>([]);
const appointments = ref<AppointmentRecord[]>([]);
const loading = ref(false);
const loadError = ref(false);
const submitting = ref(false);
const counselorKeyword = ref("");
const appointmentFilter = ref<AppointmentFilter>("upcoming");
const dialogVisible = ref(false);
const selectedCounselor = ref<AppointmentCounselor | null>(null);
const availableSlots = ref<AvailableSlot[]>([]);
const slotsLoading = ref(false);
const notifications = ref<AppointmentNotification[]>([]);
const notificationUnread = ref(0);
const notificationVisible = ref(false);
const communicationVisible = ref(false);
const communicationAppointmentId = ref<number>();
const communicationPeerName = ref("");
const communicationCanSend = ref(false);

const bookingForm = reactive({
  appointmentDate: "",
  slot: "",
  consultationType: "text" as ConsultationType,
  topic: "",
  contactPreference: "站内消息",
  userNote: "",
});

function openAppointmentCommunication(item: AppointmentRecord) {
  communicationAppointmentId.value = item.id;
  communicationPeerName.value = item.counselorName || "心理疏导师";
  communicationCanSend.value = item.status === "confirmed";
  communicationVisible.value = true;
}

function startAppointmentCall(item: AppointmentRecord) {
  if (item.consultationType !== "voice" && item.consultationType !== "video") return;
  requestAppointmentCall({
    appointmentId: item.id,
    mode: item.consultationType,
    peerName: item.counselorName || "心理疏导师",
    topic: item.topic,
  });
}

const consultationMeta: Record<ConsultationType, { label: string; icon: typeof ChatDotRound }> = {
  text: { label: "文字沟通", icon: ChatDotRound },
  voice: { label: "语音沟通", icon: Phone },
  video: { label: "视频沟通", icon: VideoCamera },
};

const statusMeta: Record<AppointmentStatus, { label: string; tone: BadgeTone }> = {
  pending: { label: "待确认", tone: "warning" },
  confirmed: { label: "已确认", tone: "success" },
  completed: { label: "已完成", tone: "info" },
  cancelled: { label: "已取消", tone: "neutral" },
};


const filterOptions: Array<{ value: AppointmentFilter; label: string }> = [
  { value: "upcoming", label: "待进行" },
  { value: "pending", label: "待确认" },
  { value: "confirmed", label: "已确认" },
  { value: "completed", label: "已完成" },
  { value: "all", label: "全部" },
];

const filteredCounselors = computed(() => {
  const keyword = counselorKeyword.value.trim().toLowerCase();
  if (!keyword) return counselors.value;
  return counselors.value.filter((item) =>
    `${item.nickname} ${item.username}`.toLowerCase().includes(keyword),
  );
});

const filteredAppointments = computed(() => {
  if (appointmentFilter.value === "all") return appointments.value;
  if (appointmentFilter.value === "upcoming") {
    return appointments.value.filter((item) =>
      item.status === "pending" || item.status === "confirmed",
    );
  }
  return appointments.value.filter((item) => item.status === appointmentFilter.value);
});

const pendingCount = computed(
  () => appointments.value.filter((item) => item.status === "pending").length,
);
const confirmedCount = computed(
  () => appointments.value.filter((item) => item.status === "confirmed").length,
);
const activeCount = computed(() => pendingCount.value + confirmedCount.value);
const availableConsultationTypes = computed<ConsultationType[]>(() => {
  const modes = selectedCounselor.value?.consultationModes || [];
  return modes.length ? modes : ["text", "voice", "video"];
});

function avatarInitial(name?: string | null) {
  return name?.trim().charAt(0) || "心";
}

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

function tomorrowString() {
  const date = new Date();
  date.setDate(date.getDate() + 1);
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, "0");
  const day = String(date.getDate()).padStart(2, "0");
  return `${year}-${month}-${day}`;
}

function disabledPastDate(date: Date) {
  const today = new Date();
  today.setHours(0, 0, 0, 0);
  return date.getTime() < today.getTime();
}

function appointmentStatusMeta(status: AppointmentStatus) {
  return statusMeta[status] || statusMeta.pending;
}

function consultationLabel(type: ConsultationType) {
  return consultationMeta[type]?.label || "心理疏导";
}

function canCancel(item: AppointmentRecord) {
  return item.status === "pending" || item.status === "confirmed";
}

async function loadData() {
  loading.value = true;
  loadError.value = false;
  try {
    const [counselorRes, appointmentRes] = await Promise.all([
      getAppointmentCounselors(),
      getMyAppointments(),
    ]);
    counselors.value = counselorRes.data || [];
    appointments.value = appointmentRes.data || [];
  } catch {
    loadError.value = true;
  } finally {
    loading.value = false;
  }
}

async function loadSlots() {
  if (!selectedCounselor.value || !bookingForm.appointmentDate) {
    availableSlots.value = [];
    return;
  }
  slotsLoading.value = true;
  try {
    const res = await getAvailableSlots(selectedCounselor.value.id, bookingForm.appointmentDate);
    availableSlots.value = res.data || [];
    if (!availableSlots.value.some((item) => item.startTime === bookingForm.slot)) {
      bookingForm.slot = "";
    }
  } catch {
    availableSlots.value = [];
  } finally {
    slotsLoading.value = false;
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

function openBooking(counselor: AppointmentCounselor) {
  selectedCounselor.value = counselor;
  bookingForm.appointmentDate = tomorrowString();
  bookingForm.slot = "";
  bookingForm.consultationType = availableConsultationTypes.value[0] || "text";
  bookingForm.topic = "";
  bookingForm.contactPreference = "站内消息";
  bookingForm.userNote = "";
  dialogVisible.value = true;
  loadSlots();
}

async function submitBooking() {
  if (!selectedCounselor.value) return;
  if (!bookingForm.appointmentDate) {
    ElMessage.warning("请选择预约日期");
    return;
  }
  const slot = availableSlots.value.find((item) => item.startTime === bookingForm.slot);
  if (!slot) {
    ElMessage.warning("请选择可预约时间段");
    return;
  }
  if (!bookingForm.topic.trim()) {
    ElMessage.warning("请简要填写咨询主题");
    return;
  }

  submitting.value = true;
  try {
    await createAppointment({
      counselorId: selectedCounselor.value.id,
      appointmentDate: bookingForm.appointmentDate,
      startTime: slot.startTime,
      endTime: slot.endTime,
      consultationType: bookingForm.consultationType,
      topic: bookingForm.topic.trim(),
      contactPreference: bookingForm.contactPreference || undefined,
      userNote: bookingForm.userNote.trim() || undefined,
    });
    dialogVisible.value = false;
    ElMessage.success("预约申请已提交，请等待疏导师确认");
    await Promise.all([loadData(), loadNotificationUnread()]);
    appointmentFilter.value = "upcoming";
  } catch {
    // 请求错误已由统一拦截器提示
  } finally {
    submitting.value = false;
  }
}

async function cancelBooking(item: AppointmentRecord) {
  try {
    await ElMessageBox.confirm(
      `确定取消与${item.counselorName}在 ${formatDate(item.appointmentDate)} ${formatTime(item.startTime)} 的预约吗？`,
      "取消预约",
      {
        confirmButtonText: "确定取消",
        cancelButtonText: "暂不取消",
        type: "warning",
      },
    );
    await cancelAppointment(item.id);
    ElMessage.success("预约已取消");
    await loadData();
  } catch (error) {
    if (error !== "cancel" && error !== "close") {
      // 请求错误已由统一拦截器提示
    }
  }
}

function showEmergency() {
  ElMessageBox.alert(
    `<div style="text-align:left;line-height:2">
      <p style="font-weight:600;color:#a1423b;">如果你正经历心理危机，请立即拨打以下电话：</p>
      <p>全国心理援助热线：<strong>400-161-9995</strong></p>
      <p>北京心理危机研究与干预中心：<strong>010-82951332</strong></p>
      <p>生命热线：<strong>400-821-1215</strong></p>
      <p style="font-size:14px;color:#737d78;">如遇紧急危险，请立即拨打 120 或前往就近医院急诊。</p>
    </div>`,
    "专业心理援助",
    { dangerouslyUseHTMLString: true, confirmButtonText: "我知道了" },
  );
}

watch(
  () => bookingForm.appointmentDate,
  () => {
    if (dialogVisible.value) loadSlots();
  },
);

onMounted(() => {
  loadData();
  loadNotificationUnread();
});
</script>

<template>
  <div class="appointment-page">
    <AppPageHeader
      title="预约心理疏导师"
      subtitle="选择适合你的疏导师与时间，提交预约申请后可在这里查看确认进度。"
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
        <AppButton variant="secondary" :loading="loading" @click="loadData">
          <template #prefix><el-icon><Refresh /></el-icon></template>
          刷新
        </AppButton>
      </template>
    </AppPageHeader>

    <section class="safety-strip">
      <span class="safety-icon"><el-icon><WarningFilled /></el-icon></span>
      <p>
        <strong>预约不适用于紧急危机场景。</strong>
        <span>如果你此刻有伤害自己的想法，请优先联系专业援助。</span>
      </p>
      <AppButton variant="text" @click="showEmergency">查看援助方式</AppButton>
    </section>

    <section class="appointment-summary" aria-label="预约概览">
      <article>
        <span>可预约疏导师</span>
        <strong>{{ counselors.length }}</strong>
        <small>位在线服务</small>
      </article>
      <article>
        <span>待确认申请</span>
        <strong>{{ pendingCount }}</strong>
        <small>等待疏导师回应</small>
      </article>
      <article>
        <span>已确认预约</span>
        <strong>{{ confirmedCount }}</strong>
        <small>请按约定时间参与</small>
      </article>
      <article>
        <span>待进行预约</span>
        <strong>{{ activeCount }}</strong>
        <small>含待确认与已确认</small>
      </article>
    </section>

    <section class="content-section">
      <div class="section-heading">
        <div>
          <span class="section-kicker">STEP 01</span>
          <h2>选择心理疏导师</h2>
          <p>所有疏导师均通过平台认证，支持文字、语音或视频沟通。</p>
        </div>
        <el-input
          v-model="counselorKeyword"
          class="counselor-search"
          placeholder="搜索疏导师姓名"
          clearable
        />
      </div>

      <div v-if="loading" class="counselor-grid">
        <el-skeleton v-for="index in 3" :key="index" animated class="counselor-skeleton">
          <template #template>
            <el-skeleton-item variant="circle" style="width: 48px; height: 48px" />
            <el-skeleton-item variant="h3" style="width: 45%; margin-top: 14px" />
            <el-skeleton-item variant="text" style="width: 80%; margin-top: 10px" />
            <el-skeleton-item variant="button" style="width: 100%; margin-top: 24px" />
          </template>
        </el-skeleton>
      </div>

      <AppEmptyState
        v-else-if="loadError"
        variant="error"
        title="预约信息加载失败"
        description="请确认后端服务已启动，然后重新加载。"
      >
        <template #actions>
          <AppButton variant="secondary" @click="loadData">重新加载</AppButton>
        </template>
      </AppEmptyState>

      <AppEmptyState
        v-else-if="filteredCounselors.length === 0"
        variant="no-results"
        title="没有找到匹配的疏导师"
        description="可以清空搜索条件后再试。"
      />

      <div v-else class="counselor-grid">
        <article v-for="counselor in filteredCounselors" :key="counselor.id" class="counselor-card">
          <div class="counselor-topline">
            <el-avatar :size="50" :src="counselor.avatar || undefined" class="counselor-avatar">
              {{ avatarInitial(counselor.nickname) }}
            </el-avatar>
            <AppStatusBadge
              :label="counselor.scheduleConfigured ? '可预约' : '暂无排班'"
              :tone="counselor.scheduleConfigured ? 'success' : 'neutral'"
            />
          </div>
          <h3>{{ counselor.nickname }}</h3>
          <p class="counselor-role">
            平台认证心理疏导师{{ counselor.experienceYears > 0 ? ` · ${counselor.experienceYears}年经验` : "" }}
          </p>
          <div class="specialty-list">
            <span v-for="specialty in counselor.specialties.slice(0, 4)" :key="specialty">{{ specialty }}</span>
            <span v-if="counselor.specialties.length === 0">心理疏导</span>
          </div>
          <p class="counselor-introduction">
            {{ counselor.introduction || "以稳定、尊重的方式陪伴你梳理当前困扰。" }}
          </p>
          <div class="mode-list">
            <span v-for="mode in counselor.consultationModes" :key="mode">
              <el-icon><component :is="consultationMeta[mode].icon" /></el-icon>
              {{ consultationMeta[mode].label }}
            </span>
            <span v-if="counselor.consultationModes.length === 0">支持多种沟通方式</span>
          </div>
          <p class="counselor-note">
            {{ counselor.scheduleConfigured ? "选择日期后可查看该疏导师的真实可预约时段。" : "该疏导师尚未设置排班，请稍后再试。" }}
          </p>
          <AppButton
            variant="primary"
            block
            :disabled="!counselor.scheduleConfigured"
            @click="openBooking(counselor)"
          >
            {{ counselor.scheduleConfigured ? "立即预约" : "暂不可预约" }}
          </AppButton>
        </article>
      </div>
    </section>

    <section class="content-section appointment-records">
      <div class="section-heading records-heading">
        <div>
          <span class="section-kicker">STEP 02</span>
          <h2>我的预约</h2>
          <p>查看申请进度、约定时间与疏导师备注。</p>
        </div>
        <div class="filter-group" role="tablist" aria-label="预约状态筛选">
          <button
            v-for="option in filterOptions"
            :key="option.value"
            type="button"
            :class="{ active: appointmentFilter === option.value }"
            @click="appointmentFilter = option.value"
          >
            {{ option.label }}
          </button>
        </div>
      </div>

      <AppEmptyState
        v-if="!loading && filteredAppointments.length === 0"
        :title="appointmentFilter === 'upcoming' ? '暂无待进行的预约' : '暂无预约记录'"
        description="选择一位心理疏导师，提交你的第一次预约申请。"
        compact
      />

      <div v-else class="record-list">
        <article v-for="item in filteredAppointments" :key="item.id" class="record-card">
          <div class="record-date">
            <el-icon><Calendar /></el-icon>
            <strong>{{ formatDate(item.appointmentDate) }}</strong>
            <span>{{ formatTime(item.startTime) }} - {{ formatTime(item.endTime) }}</span>
          </div>
          <div class="record-main">
            <div class="record-title-row">
              <div>
                <h3>{{ item.topic }}</h3>
                <p>与 {{ item.counselorName }} · {{ consultationLabel(item.consultationType) }}</p>
              </div>
              <AppStatusBadge
                :label="appointmentStatusMeta(item.status).label"
                :tone="appointmentStatusMeta(item.status).tone"
              />
            </div>
            <div class="record-details">
              <span><el-icon><Clock /></el-icon>提交于 {{ new Date(item.createTime).toLocaleString("zh-CN") }}</span>
              <span v-if="item.contactPreference">联系方式：{{ item.contactPreference }}</span>
              <span v-if="item.userNote">补充说明：{{ item.userNote }}</span>
              <span v-if="item.counselorNote" class="counselor-note-text">疏导师备注：{{ item.counselorNote }}</span>
            </div>
          </div>
          <div v-if="canCancel(item) || item.status === 'confirmed' || item.status === 'completed'" class="record-actions">
            <AppButton
              v-if="item.status === 'confirmed' || item.status === 'completed'"
              variant="primary"
              @click="openAppointmentCommunication(item)"
            >
              进入沟通
            </AppButton>
            <AppButton
              v-if="item.status === 'confirmed' && item.consultationType !== 'text'"
              variant="secondary"
              @click="startAppointmentCall(item)"
            >
              {{ item.consultationType === "video" ? "视频通话" : "语音通话" }}
            </AppButton>
            <AppButton v-if="canCancel(item)" variant="text" @click="cancelBooking(item)">取消预约</AppButton>
          </div>
        </article>
      </div>
    </section>

    <el-dialog
      v-model="dialogVisible"
      title="提交预约申请"
      width="560px"
      class="appointment-dialog"
      destroy-on-close
    >
      <div v-if="selectedCounselor" class="dialog-counselor">
        <el-avatar :size="42" :src="selectedCounselor.avatar || undefined">
          {{ avatarInitial(selectedCounselor.nickname) }}
        </el-avatar>
        <div>
          <strong>{{ selectedCounselor.nickname }}</strong>
          <span>平台认证心理疏导师</span>
        </div>
        <el-icon class="dialog-check"><CircleCheck /></el-icon>
      </div>

      <el-form label-position="top" class="booking-form">
        <div class="form-row">
          <el-form-item label="预约日期" required>
            <el-date-picker
              v-model="bookingForm.appointmentDate"
              type="date"
              value-format="YYYY-MM-DD"
              placeholder="选择日期"
              :disabled-date="disabledPastDate"
              style="width: 100%"
            />
          </el-form-item>
          <el-form-item label="咨询方式" required>
            <el-select v-model="bookingForm.consultationType" style="width: 100%">
              <el-option
                v-for="mode in availableConsultationTypes"
                :key="mode"
                :label="consultationMeta[mode].label"
                :value="mode"
              />
            </el-select>
          </el-form-item>
        </div>

        <el-form-item label="预约时间段" required>
          <div v-if="slotsLoading" class="slot-loading">正在读取可预约时段...</div>
          <AppEmptyState
            v-else-if="availableSlots.length === 0"
            title="当天暂无可预约时段"
            description="请选择其他日期，或联系疏导师确认排班。"
            compact
          />
          <el-radio-group v-else v-model="bookingForm.slot" class="slot-group">
            <el-radio-button v-for="slot in availableSlots" :key="slot.startTime" :value="slot.startTime">
              {{ slot.label }}
            </el-radio-button>
          </el-radio-group>
        </el-form-item>

        <el-form-item label="咨询主题" required>
          <el-input
            v-model="bookingForm.topic"
            maxlength="500"
            show-word-limit
            placeholder="例如：近期持续焦虑，希望学习情绪调节方法"
          />
        </el-form-item>

        <el-form-item label="联系方式偏好">
          <el-select v-model="bookingForm.contactPreference" style="width: 100%">
            <el-option label="站内消息" value="站内消息" />
            <el-option label="平台电话" value="平台电话" />
            <el-option label="短信提醒" value="短信提醒" />
          </el-select>
        </el-form-item>

        <el-form-item label="补充说明">
          <el-input
            v-model="bookingForm.userNote"
            type="textarea"
            :rows="3"
            maxlength="1000"
            show-word-limit
            placeholder="可以补充方便沟通的时间、当前困扰或希望获得的帮助"
          />
        </el-form-item>
      </el-form>

      <template #footer>
        <div class="dialog-footer">
          <AppButton variant="secondary" @click="dialogVisible = false">暂不预约</AppButton>
          <AppButton variant="primary" :loading="submitting" @click="submitBooking">
            提交预约申请
          </AppButton>
        </div>
      </template>
    </el-dialog>
    <CommunicationDrawer
      v-model="communicationVisible"
      :appointment-id="communicationAppointmentId"
      :peer-name="communicationPeerName"
      role="user"
      :can-send="communicationCanSend"
    />
  </div>
</template>

<style scoped>
.appointment-page {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.safety-strip {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 14px;
  border: 1px solid #e7d7c9;
  border-left: 3px solid var(--mb-warning);
  border-radius: var(--mb-radius);
  background: #faf5ed;
}

.safety-icon {
  display: flex;
  align-items: center;
  color: var(--mb-warning);
  font-size: 18px;
}

.safety-strip p {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  min-width: 0;
  color: var(--mb-text-secondary);
  font-size: 13px;
  line-height: 1.6;
}

.safety-strip strong {
  color: var(--mb-text);
  font-weight: 600;
}

.safety-strip :deep(.app-button) {
  margin-left: auto;
}

.appointment-summary {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  border: 1px solid var(--mb-border);
  border-radius: var(--mb-radius-lg);
  background: var(--mb-card);
  overflow: hidden;
}

.appointment-summary article {
  display: grid;
  grid-template-columns: 1fr auto;
  gap: 4px 12px;
  padding: 16px 18px;
  border-right: 1px solid var(--mb-border);
}

.appointment-summary article:last-child {
  border-right: 0;
}

.appointment-summary span,
.appointment-summary small {
  color: var(--mb-text-muted);
  font-size: 12px;
}

.appointment-summary strong {
  grid-row: span 2;
  align-self: center;
  color: var(--mb-primary);
  font-size: 26px;
  font-weight: 600;
  letter-spacing: -0.03em;
}

.content-section {
  padding: 22px;
  border: 1px solid var(--mb-border);
  border-radius: var(--mb-radius-lg);
  background: var(--mb-card);
}

.section-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 20px;
  margin-bottom: 18px;
}

.section-heading h2 {
  margin: 4px 0 5px;
  color: var(--mb-text);
  font-size: 18px;
  font-weight: 600;
}

.section-heading p {
  color: var(--mb-text-muted);
  font-size: 13px;
  line-height: 1.6;
}

.section-kicker {
  color: var(--mb-primary);
  font-size: 11px;
  font-weight: 650;
  letter-spacing: 0.12em;
}

.counselor-search {
  width: 240px;
  flex: 0 0 auto;
}

.counselor-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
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

.counselor-card,
.counselor-skeleton {
  min-width: 0;
  padding: 18px;
  border: 1px solid var(--mb-border);
  border-radius: var(--mb-radius-lg);
  background: #fffefa;
}

.counselor-card {
  display: flex;
  flex-direction: column;
  transition: border-color var(--mb-motion), transform var(--mb-motion);
}

.counselor-card:hover {
  border-color: var(--mb-border-strong);
  transform: translateY(-2px);
}

.counselor-topline {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
}

.counselor-avatar {
  color: var(--mb-primary);
  background: var(--mb-primary-soft);
  font-weight: 650;
}

.counselor-card h3 {
  margin: 14px 0 3px;
  color: var(--mb-text);
  font-size: 16px;
  font-weight: 600;
}

.counselor-role {
  color: var(--mb-text-muted);
  font-size: 12px;
}

.specialty-list {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 13px;
}

.specialty-list span {
  padding: 3px 7px;
  border: 1px solid rgba(36, 91, 82, 0.13);
  border-radius: 999px;
  color: var(--mb-primary);
  background: var(--mb-primary-soft);
  font-size: 11px;
}

.counselor-introduction {
  display: -webkit-box;
  margin: 12px 0;
  overflow: hidden;
  color: var(--mb-text-secondary);
  font-size: 12px;
  line-height: 1.65;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 3;
}

.mode-list {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin: 14px 0;
}

.mode-list span {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 4px 7px;
  border-radius: 999px;
  color: var(--mb-text-secondary);
  background: var(--mb-surface-muted);
  font-size: 11px;
}

.counselor-note {
  margin-bottom: 16px;
  color: var(--mb-text-muted);
  font-size: 12px;
  line-height: 1.65;
}

.counselor-card :deep(.app-button) {
  margin-top: auto;
}

.records-heading {
  align-items: center;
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

.record-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.record-card {
  display: grid;
  grid-template-columns: 160px minmax(0, 1fr) auto;
  gap: 18px;
  padding: 16px;
  border: 1px solid var(--mb-border);
  border-radius: var(--mb-radius);
}

.record-date {
  display: grid;
  grid-template-columns: auto 1fr;
  align-content: start;
  gap: 5px 8px;
  padding-right: 16px;
  border-right: 1px solid var(--mb-border);
}

.record-date .el-icon {
  grid-row: span 2;
  margin-top: 2px;
  color: var(--mb-primary);
}

.record-date strong {
  color: var(--mb-text);
  font-size: 13px;
  font-weight: 600;
}

.record-date span {
  color: var(--mb-text-muted);
  font-size: 12px;
}

.record-title-row {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
}

.record-title-row h3 {
  color: var(--mb-text);
  font-size: 14px;
  font-weight: 600;
}

.record-title-row p {
  margin-top: 4px;
  color: var(--mb-text-muted);
  font-size: 12px;
}

.record-details {
  display: flex;
  flex-wrap: wrap;
  gap: 5px 16px;
  margin-top: 12px;
  color: var(--mb-text-muted);
  font-size: 12px;
  line-height: 1.6;
}

.record-details span {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.counselor-note-text {
  color: var(--mb-warning);
}

.record-actions {
  display: flex;
  align-items: flex-end;
}

.slot-loading {
  width: 100%;
  padding: 12px;
  border-radius: var(--mb-radius);
  color: var(--mb-text-muted);
  background: var(--mb-surface-muted);
  font-size: 12px;
  text-align: center;
}

.dialog-counselor {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 16px;
  padding: 12px;
  border-radius: var(--mb-radius);
  background: var(--mb-primary-soft);
}

.dialog-counselor > div {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.dialog-counselor strong {
  color: var(--mb-text);
  font-size: 13px;
}

.dialog-counselor span {
  color: var(--mb-text-muted);
  font-size: 11px;
}

.dialog-check {
  margin-left: auto;
  color: var(--mb-success);
}

.form-row {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 14px;
}

.slot-group {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  width: 100%;
  gap: 6px;
}

.slot-group :deep(.el-radio-button__inner) {
  width: 100%;
  padding: 8px 6px;
  font-size: 12px;
}

.dialog-footer {
  display: flex;
  justify-content: flex-end;
  gap: 6px;
}

:deep(.appointment-dialog) {
  border-radius: var(--mb-radius-lg);
}

@media (max-width: 1080px) {
  .appointment-summary {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .appointment-summary article:nth-child(2) {
    border-right: 0;
  }

  .appointment-summary article:nth-child(-n + 2) {
    border-bottom: 1px solid var(--mb-border);
  }

  .counselor-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .record-card {
    grid-template-columns: 140px minmax(0, 1fr);
  }

  .record-actions {
    grid-column: 2;
    justify-content: flex-end;
  }
}

@media (max-width: 720px) {
  .safety-strip {
    align-items: flex-start;
  }

  .safety-strip :deep(.app-button) {
    margin-left: 0;
  }

  .appointment-summary,
  .counselor-grid,
  .form-row {
    grid-template-columns: 1fr;
  }

  .appointment-summary article {
    border-right: 0;
    border-bottom: 1px solid var(--mb-border);
  }

  .appointment-summary article:last-child {
    border-bottom: 0;
  }

  .section-heading,
  .records-heading {
    align-items: stretch;
    flex-direction: column;
  }

  .counselor-search {
    width: 100%;
  }

  .filter-group {
    overflow-x: auto;
  }

  .record-card {
    grid-template-columns: 1fr;
    gap: 12px;
  }

  .record-date {
    padding-right: 0;
    padding-bottom: 10px;
    border-right: 0;
    border-bottom: 1px solid var(--mb-border);
  }

  .record-actions {
    grid-column: 1;
  }

  .slot-group {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  :deep(.appointment-dialog) {
    width: calc(100vw - 28px) !important;
  }
}
</style>
