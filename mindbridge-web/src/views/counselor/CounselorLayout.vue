<script setup lang="ts">
import { ref, computed, onMounted, onUnmounted } from "vue";
import { useRouter } from "vue-router";
import {
  Bell,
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
import { getCommunicationUnreadCount } from "@/api/communication";
import { getFeedbackUnreadCount } from "@/api/feedback";
import { ElMessageBox } from "element-plus";

const router = useRouter();
const userStore = useUserStore();

const isCollapse = ref(false);
const isMobile = ref(false);
const mobileSidebarVisible = ref(false);

const displayName = computed(() => userStore.username || "疏导师");

/** 人工跟进菜单未读回复角标 */
const counselorUnread = ref(0);
const feedbackUnread = ref(0);
let unreadTimer: ReturnType<typeof setInterval> | null = null;

async function refreshUnread() {
  try {
    const [commRes, feedbackRes] = await Promise.all([getCommunicationUnreadCount(), getFeedbackUnreadCount()]);
    if (commRes.code === 200 && commRes.data) counselorUnread.value = commRes.data.count;
    if (feedbackRes.code === 200 && feedbackRes.data) feedbackUnread.value = feedbackRes.data.count;
  } catch {
    // 拦截器已提示
  }
}

/** 侧边栏菜单项 */
const menuItems = [
  { path: "/counselor/home", icon: Bell, label: "预警工作台", disabled: false },
  { path: "/counselor/session", icon: ChatLineRound, label: "脱敏会话查看", disabled: false },
  { path: "/counselor/followup", icon: Files, label: "人工跟进", disabled: false },
  { path: "/counselor/feedback", icon: Collection, label: "案例标注反馈", disabled: false },
  { path: "/counselor/stats", icon: DataAnalysis, label: "个人工作统计", disabled: false },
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
  unreadTimer = setInterval(refreshUnread, 30000);
});

onUnmounted(() => {
  window.removeEventListener("resize", checkMobile);
  if (unreadTimer) clearInterval(unreadTimer);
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
          <div class="logo-area" @click="router.push('/counselor/home')">
            <svg width="28" height="28" viewBox="0 0 56 56" fill="none">
              <circle cx="28" cy="28" r="26" fill="#6C9BCF" opacity="0.15" />
              <circle cx="28" cy="28" r="18" fill="#7DCEA0" opacity="0.25" />
              <path
                d="M28 14 L28 22 M28 34 L28 42 M18 28 L24 28 M32 28 L38 28"
                stroke="#6C9BCF"
                stroke-width="2.5"
                stroke-linecap="round"
                opacity="0.6"
              />
              <circle cx="28" cy="28" r="6" fill="#6C9BCF" />
              <circle cx="28" cy="28" r="3" fill="white" />
            </svg>
            <span class="logo-text">MindBridge <span class="logo-sub">疏导师端</span></span>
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
          :width="isCollapse && !isMobile ? '64px' : '220px'"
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
                    v-if="item.path === '/counselor/followup' && counselorUnread > 0"
                    class="menu-unread-badge"
                  >{{ counselorUnread > 99 ? '99+' : counselorUnread }}</span>
                  <span
                    v-if="item.path === '/counselor/feedback' && feedbackUnread > 0"
                    class="menu-unread-badge"
                  >{{ feedbackUnread > 99 ? '99+' : feedbackUnread }}</span>
                </span>
                <el-tag v-if="item.disabled" size="small" type="info" class="dev-tag">开发中</el-tag>
              </template>
            </el-menu-item>
          </el-menu>
        </el-aside>

        <el-main class="layout-main">
          <router-view :key="$route.fullPath" />
        </el-main>
      </el-container>
    </el-container>
  </div>
</template>

<style scoped>
.layout-wrapper {
  height: 100vh;
  overflow: hidden;
  background: var(--mb-bg);
}

.layout-container {
  height: 100%;
}

.mobile-overlay {
  position: fixed;
  inset: 0;
  z-index: 999;
  background: rgba(0, 0, 0, 0.35);
  backdrop-filter: blur(2px);
  -webkit-backdrop-filter: blur(2px);
  animation: fadeIn 0.2s ease;
}

@keyframes fadeIn {
  from { opacity: 0; }
  to { opacity: 1; }
}

.layout-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 60px;
  padding: 0 20px;
  background: var(--mb-card);
  border-bottom: 1px solid rgba(108, 155, 207, 0.08);
  box-shadow: 0 1px 4px rgba(0, 0, 0, 0.04);
  z-index: 100;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 12px;
}

.collapse-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  border: none;
  border-radius: 8px;
  background: transparent;
  color: #606266;
  cursor: pointer;
  transition: all 0.2s;
}

.collapse-btn:hover {
  background: rgba(108, 155, 207, 0.08);
  color: var(--mb-primary);
}

.logo-area {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
}

.logo-text {
  font-size: 17px;
  font-weight: 700;
  color: var(--mb-primary-dark);
  letter-spacing: 1px;
}

.logo-sub {
  font-weight: 400;
  color: #8ab4d4;
  font-size: 13px;
  margin-left: 2px;
}

.header-right {
  display: flex;
  align-items: center;
}

.user-dropdown-trigger {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  padding: 4px 10px;
  border-radius: 8px;
  transition: background 0.2s;
}

.user-dropdown-trigger:hover {
  background: rgba(108, 155, 207, 0.06);
}

.user-avatar {
  background: linear-gradient(135deg, var(--mb-primary), var(--mb-secondary));
  flex-shrink: 0;
}

.user-name {
  font-size: 14px;
  font-weight: 500;
  color: #303133;
  max-width: 100px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.dropdown-arrow {
  color: #909399;
  font-size: 12px;
}

.main-area {
  height: calc(100vh - 60px);
}

.layout-aside {
  background: #fafbfc;
  border-right: 1px solid rgba(108, 155, 207, 0.06);
  overflow: hidden;
  transition: width 0.28s ease;
}

.sidebar-menu {
  height: 100%;
  border-right: none;
  background: transparent;
}

.sidebar-menu:not(.el-menu--collapse) {
  width: 220px;
}

.sidebar-menu .el-menu-item {
  margin: 2px 8px;
  border-radius: 8px;
  padding-left: 12px !important;
  height: 44px;
  line-height: 44px;
  color: #606266;
  font-size: 14px;
  transition: all 0.2s;
}

.sidebar-menu .el-menu-item:hover {
  background: rgba(108, 155, 207, 0.06);
  color: var(--mb-primary);
}

.sidebar-menu .el-menu-item.is-active {
  background: rgba(79, 137, 196, 0.11);
  color: var(--mb-primary);
  font-weight: 600;
}

.sidebar-menu .el-menu-item .el-icon {
  color: inherit;
  font-size: 18px;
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
  margin-left: auto;
  flex: 0 0 auto;
  min-width: 18px;
  height: 18px;
  padding: 0 5px;
  border-radius: 9px;
  background: #f56c6c;
  color: #fff;
  font-size: 11px;
  font-weight: 600;
  line-height: 18px;
  text-align: center;
  font-variant-numeric: tabular-nums;
  box-shadow: 0 1px 4px rgba(245, 108, 108, 0.28);
}

.dev-tag {
  margin-left: 6px;
  transform: scale(0.85);
}

.layout-main {
  padding: 24px;
  background: var(--mb-bg);
  overflow-y: auto;
}

@media (max-width: 768px) {
  .layout-aside {
    position: fixed;
    top: 60px;
    left: 0;
    bottom: 0;
    z-index: 1000;
    width: 220px !important;
    transform: translateX(-100%);
    transition: transform 0.28s ease;
    box-shadow: 2px 0 12px rgba(0, 0, 0, 0.08);
  }

  .layout-aside.aside-mobile-open {
    transform: translateX(0);
  }

  .layout-aside.aside-collapsed {
    width: 220px !important;
  }

  .logo-sub {
    display: none;
  }

  .layout-header {
    padding: 0 12px;
  }

  .layout-main {
    padding: 16px;
  }
}
</style>


