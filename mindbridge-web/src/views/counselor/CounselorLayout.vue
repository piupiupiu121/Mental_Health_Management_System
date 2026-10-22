<script setup lang="ts">
import { ref, computed, onMounted, onUnmounted } from "vue";
import { useRouter } from "vue-router";
import {
  Calendar,
  ChatLineRound,
  Files,
  Collection,
  DataAnalysis,
  User,
  Expand,
  Fold,
  ArrowDown,
  SwitchButton,
} from "@element-plus/icons-vue";
import { useUserStore } from "@/stores/user";
import AppBrand from "@/components/common/AppBrand.vue";
import AppointmentCallCenter from "@/components/communication/AppointmentCallCenter.vue";
import { getCommunicationUnreadCount } from "@/api/communication";
import { getFeedbackUnreadCount } from "@/api/feedback";
import { getAppointmentUnreadCount } from "@/api/appointment";
import { getAppointmentCommunicationUnreadCount } from "@/api/appointmentCommunication";
import { getAlertStats } from "@/api/counselor";
import type { Client, StompSubscription } from "@stomp/stompjs";
import { createStompClient } from "@/utils/stomp";
import { markCounselorAlertReceived, type CounselorAlertPush } from "@/utils/alertRealtime";
import { ElMessageBox, ElNotification } from "element-plus";

const router = useRouter();
const userStore = useUserStore();

const isCollapse = ref(false);
const isMobile = ref(false);
const mobileSidebarVisible = ref(false);

const displayName = computed(() => userStore.username || "疏导师");

/** 人工跟进菜单未读回复角标 */
const counselorUnread = ref(0);
const feedbackUnread = ref(0);
const appointmentUnread = ref(0);
const appointmentChatUnread = ref(0);
const alertPending = ref(0);
const caseBadgeCount = computed(() => counselorUnread.value + alertPending.value);
let unreadTimer: ReturnType<typeof setInterval> | null = null;
let alertClient: Client | null = null;
let alertSubscription: StompSubscription | null = null;

async function refreshUnread() {
  try {
    const [commRes, feedbackRes, appointmentRes, appointmentChatRes, alertStatsRes] = await Promise.all([
      getCommunicationUnreadCount(),
      getFeedbackUnreadCount(),
      getAppointmentUnreadCount(),
      getAppointmentCommunicationUnreadCount(),
      getAlertStats(),
    ]);
    if (commRes.code === 200 && commRes.data) counselorUnread.value = commRes.data.count;
    if (feedbackRes.code === 200 && feedbackRes.data) feedbackUnread.value = feedbackRes.data.count;
    if (appointmentRes.code === 200 && appointmentRes.data) appointmentUnread.value = appointmentRes.data.count;
    if (appointmentChatRes.code === 200 && appointmentChatRes.data) appointmentChatUnread.value = appointmentChatRes.data.count;
    if (alertStatsRes.code === 200 && alertStatsRes.data) alertPending.value = alertStatsRes.data.pending;
  } catch {
    // 拦截器已提示
  }
}

/** 侧边栏菜单项 */
const menuItems = [
  { path: "/counselor/cases", icon: Files, label: "案例工作台", disabled: false },
  { path: "/counselor/appointments", icon: Calendar, label: "预约管理", disabled: false },
  { path: "/counselor/session", icon: ChatLineRound, label: "会话检索", disabled: false },
  { path: "/counselor/feedback", icon: Collection, label: "案例反馈", disabled: false },
  { path: "/counselor/stats", icon: DataAnalysis, label: "工作统计", disabled: false },
];

const activeMenu = computed(() => router.currentRoute.value.path);

function toggleCollapse() {
  if (isMobile.value) {
    mobileSidebarVisible.value = !mobileSidebarVisible.value;
  } else {
    isCollapse.value = !isCollapse.value;
  }
}

function closeMobileSidebar() {
  if (isMobile.value) {
    mobileSidebarVisible.value = false;
  }
}

function handleCommand(command: string) {
  switch (command) {
    case "logout":
      ElMessageBox.confirm("确定要退出登录吗？", "提示", {
        confirmButtonText: "确定",
        cancelButtonText: "取消",
        type: "warning",
      })
        .then(() => userStore.logout())
        .catch(() => {});
      break;
  }
}

function connectAlertSocket() {
  alertClient = createStompClient(() => {
    alertSubscription = alertClient?.subscribe("/user/queue/counselor-alerts", (frame) => {
      try {
        const payload = JSON.parse(frame.body) as CounselorAlertPush;
        markCounselorAlertReceived(payload);
        alertPending.value += 1;
        const levelLabel = payload.riskLevel === "high" ? "高风险" : payload.riskLevel === "medium" ? "中风险" : "低风险";
        ElNotification({
          title: payload.sourceLabel === "情绪打卡" ? "新的情绪预警" : "新的风险预警",
          message: `${payload.userCode} · ${levelLabel} · ${payload.triggerContent}`,
          type: payload.riskLevel === "high" ? "error" : "warning",
          duration: payload.riskLevel === "high" ? 12000 : 8000,
        });
      } catch {
        // 忽略无法解析的推送
      }
    }) ?? null;
  });
  alertClient.activate();
}

function disconnectAlertSocket() {
  if (alertSubscription) {
    try { alertSubscription.unsubscribe(); } catch { /* ignore */ }
    alertSubscription = null;
  }
  if (alertClient) {
    try { alertClient.deactivate(); } catch { /* ignore */ }
    alertClient = null;
  }
}
function checkMobile() {
  isMobile.value = window.innerWidth < 768;
  if (!isMobile.value) {
    mobileSidebarVisible.value = false;
  }
}

onMounted(() => {
  checkMobile();
  window.addEventListener("resize", checkMobile);
  userStore.restoreFromLocal();
  refreshUnread();
  connectAlertSocket();
  unreadTimer = setInterval(refreshUnread, 30000);
});

onUnmounted(() => {
  window.removeEventListener("resize", checkMobile);
  if (unreadTimer) clearInterval(unreadTimer);
  disconnectAlertSocket();
});
</script>

<template>
  <div class="layout-wrapper">
    <div
      v-if="isMobile && mobileSidebarVisible"
      class="mobile-overlay"
      @click="closeMobileSidebar"
    />

    <el-container class="layout-container">
      <!-- ===== 顶部导航栏 ===== -->
      <el-header class="layout-header">
        <div class="header-left">
          <button class="collapse-btn" aria-label="展开或收起侧边栏" @click="toggleCollapse" :title="isCollapse ? '展开侧栏' : '收起侧栏'">
            <el-icon :size="20">
              <Fold v-if="!isCollapse || isMobile" />
              <Expand v-else />
            </el-icon>
          </button>
          <div class="logo-area" @click="router.push('/counselor/cases')">
            <AppBrand subtitle="疏导师端" />
          </div>
        </div>

        <div class="header-right">
          <el-dropdown trigger="click" @command="handleCommand">
            <span class="user-dropdown-trigger">
              <el-avatar :size="32" class="user-avatar">
                <el-icon :size="18"><User /></el-icon>
              </el-avatar>
              <span class="user-name">{{ displayName }}</span>
              <el-icon class="dropdown-arrow"><ArrowDown /></el-icon>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item divided command="logout">
                  <el-icon><SwitchButton /></el-icon>退出登录
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>

      <!-- ===== 主体区域 ===== -->
      <el-container class="main-area">
        <el-aside
          :class="[
            'layout-aside',
            isCollapse && !isMobile ? 'aside-collapsed' : '',
            isMobile ? 'aside-mobile' : '',
            isMobile && mobileSidebarVisible ? 'aside-mobile-open' : '',
          ]"
          :width="isCollapse && !isMobile ? '60px' : '204px'"
        >
          <el-menu
            :default-active="activeMenu"
            :router="true"
            :collapse="isCollapse && !isMobile"
            :collapse-transition="false"
            class="sidebar-menu"
            @select="closeMobileSidebar"
          >
            <el-menu-item
              v-for="item in menuItems"
              :key="item.path"
              :index="item.path"
              :disabled="item.disabled"
            >
              <el-icon><component :is="item.icon" /></el-icon>
              <template #title>
                <span class="menu-label-row">
                  <span class="menu-label-text">{{ item.label }}</span>
                  <span
                    v-if="item.path === '/counselor/cases' && caseBadgeCount > 0"
                    class="menu-unread-badge"
                  >{{ caseBadgeCount > 99 ? '99+' : caseBadgeCount }}</span>
                  <span
                    v-if="item.path === '/counselor/feedback' && feedbackUnread > 0"
                    class="menu-unread-badge"
                  >{{ feedbackUnread > 99 ? '99+' : feedbackUnread }}</span>                  <span
                    v-if="item.path === '/counselor/appointments' && appointmentUnread + appointmentChatUnread > 0"
                    class="menu-unread-badge"
                  >{{ appointmentUnread + appointmentChatUnread > 99 ? '99+' : appointmentUnread + appointmentChatUnread }}</span>
                </span>
                <el-tag v-if="item.disabled" size="small" type="info" class="dev-tag">开发中</el-tag>
              </template>
            </el-menu-item>
          </el-menu>
        </el-aside>

        <el-main class="layout-main">
          <router-view v-slot="{ Component }">
            <transition name="page-fade" mode="out-in">
              <component :is="Component" :key="$route.fullPath" />
            </transition>
          </router-view>
        </el-main>
      </el-container>
    </el-container>
    <AppointmentCallCenter role="counselor" />
  </div>
</template>

<style scoped>
.layout-wrapper {
  height: 100vh;
  overflow: hidden;
  background: var(--mb-bg);
}

.layout-container,
.main-area {
  height: 100%;
}

.mobile-overlay {
  position: fixed;
  inset: 0;
  z-index: 999;
  background: rgba(23, 58, 53, 0.32);
}

.layout-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: var(--mb-header-height);
  padding: 0 20px;
  background: var(--mb-card);
  border-bottom: 1px solid var(--mb-border);
  z-index: 100;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 10px;
}

.collapse-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  border: 1px solid transparent;
  border-radius: var(--mb-radius-sm);
  background: transparent;
  color: var(--mb-text-secondary);
  cursor: pointer;
  transition:
    color var(--mb-motion),
    background-color var(--mb-motion),
    border-color var(--mb-motion);
}

.collapse-btn:hover {
  border-color: var(--mb-border);
  background: var(--mb-surface-muted);
  color: var(--mb-primary);
}

.logo-area {
  display: flex;
  align-items: center;
  cursor: pointer;
}

.header-right {
  display: flex;
  align-items: center;
}

.user-dropdown-trigger {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 5px 10px;
  border-radius: var(--mb-radius-sm);
  cursor: pointer;
  transition: background-color var(--mb-motion);
}

.user-dropdown-trigger:hover {
  background: var(--mb-surface-muted);
}

.user-avatar {
  color: #fffdf9;
  background: var(--mb-primary);
}

.user-name {
  max-width: 110px;
  overflow: hidden;
  color: var(--mb-text);
  font-size: 14px;
  font-weight: 500;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.dropdown-arrow {
  color: var(--mb-text-muted);
  font-size: 13px;
}

.main-area {
  height: calc(100vh - var(--mb-header-height));
}

.layout-aside {
  overflow: hidden;
  background: var(--mb-card);
  border-right: 1px solid var(--mb-border);
  transition: width var(--mb-motion);
}

.sidebar-menu {
  height: 100%;
  padding: 10px 8px;
  border-right: none;
  background: transparent;
}

.sidebar-menu:not(.el-menu--collapse) {
  width: 224px;
}

.sidebar-menu .el-menu-item {
  height: 42px;
  margin: 3px 0;
  padding-left: 13px !important;
  border-radius: var(--mb-radius-sm);
  color: var(--mb-text-secondary);
  font-size: 14px;
  line-height: 42px;
  transition:
    color var(--mb-motion),
    background-color var(--mb-motion);
}

.sidebar-menu .el-menu-item:hover {
  color: var(--mb-primary);
  background: var(--mb-surface-muted);
}

.sidebar-menu .el-menu-item.is-active {
  color: var(--mb-primary-dark);
  background: var(--mb-primary-soft);
  font-weight: 600;
  box-shadow: inset 3px 0 var(--mb-primary);
}

.sidebar-menu .el-menu-item .el-icon {
  color: inherit;
  font-size: 17px;
}

.menu-label-row {
  display: flex;
  align-items: center;
  width: 100%;
  min-width: 0;
  gap: 8px;
}

.menu-label-text {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.menu-unread-badge {
  min-width: 18px;
  height: 18px;
  margin-left: auto;
  padding: 0 5px;
  flex: 0 0 auto;
  border-radius: 4px;
  color: #fff;
  background: var(--mb-danger);
  font-size: 13px;
  font-weight: 600;
  line-height: 18px;
  text-align: center;
  font-variant-numeric: tabular-nums;
}

.dev-tag {
  margin-left: 4px;
  transform: scale(0.85);
}

.layout-main {
  padding: 26px;
  overflow-y: auto;
  background: var(--mb-bg);
}

@media (max-width: 768px) {
  .layout-aside {
    position: fixed;
    top: var(--mb-header-height);
    bottom: 0;
    left: 0;
    z-index: 1000;
    width: 224px !important;
    transform: translateX(-100%);
    box-shadow: var(--mb-shadow);
    transition: transform var(--mb-motion);
  }

  .layout-aside.aside-mobile-open {
    transform: translateX(0);
  }

  .layout-aside.aside-collapsed {
    width: 224px !important;
  }

  .layout-header {
    padding: 0 12px;
  }

  .layout-main {
    padding: 18px 16px 24px;
  }

  :deep(.app-brand-copy small) {
    display: none;
  }
}

/* Editorial workbench layout */
.layout-header { border-bottom-color: var(--mb-border-strong); box-shadow: none !important; }
.collapse-btn { border-radius: 2px !important; }
.user-dropdown-trigger { border-radius: 2px !important; }
.user-avatar { border-radius: 3px !important; }
.layout-aside { background: var(--mb-card) !important; border-right-color: var(--mb-border) !important; }
.sidebar-menu { padding: 8px 0 !important; }
.sidebar-menu:not(.el-menu--collapse) { width: 204px !important; }
.sidebar-menu .el-menu-item { height: 38px !important; margin: 0 !important; padding-left: 16px !important; border-left: 2px solid transparent; border-radius: 0 !important; color: var(--mb-text-secondary) !important; font-size: 13px !important; line-height: 38px !important; box-shadow: none !important; }
.sidebar-menu .el-menu-item:hover { background: var(--mb-surface-muted) !important; color: var(--mb-text) !important; }
.sidebar-menu .el-menu-item.is-active { background: transparent !important; color: var(--mb-primary-dark) !important; border-left-color: var(--mb-primary); font-weight: 620 !important; box-shadow: none !important; }
.sidebar-menu .el-menu-item .el-icon { font-size: 15px !important; }
.menu-unread-badge { min-width: 16px !important; height: 16px !important; border-radius: 2px !important; font-size: 13px !important; line-height: 16px !important; }
.layout-main { padding: 24px !important; }
@media (max-width: 768px) { .layout-aside { width: 204px !important; } .layout-aside.aside-collapsed { width: 204px !important; } .layout-main { padding: 18px 14px 24px !important; } }
</style>
