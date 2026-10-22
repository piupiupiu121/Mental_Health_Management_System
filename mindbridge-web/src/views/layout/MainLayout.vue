<script setup lang="ts">
import { ref, onMounted, onUnmounted, computed } from "vue";
import { useRouter } from "vue-router";
import {
  HomeFilled,
  Calendar,
  ChatDotRound,
  ChatLineRound,
  EditPen,
  Document,
  TrendCharts,
  User,
  Expand,
  Fold,
  ArrowDown,
  Edit,
  SwitchButton,
} from "@element-plus/icons-vue";
import { useUserStore } from "@/stores/user";
import AppBrand from "@/components/common/AppBrand.vue";
import AppointmentCallCenter from "@/components/communication/AppointmentCallCenter.vue";
import { getCommunicationUnreadCount } from "@/api/communication";
import { getFeedbackUnreadCount } from "@/api/feedback";
import { getAppointmentUnreadCount } from "@/api/appointment";
import { getAppointmentCommunicationUnreadCount } from "@/api/appointmentCommunication";
import { ElMessageBox } from "element-plus";

const router = useRouter();
const userStore = useUserStore();

/** 侧边栏折叠状态 */
const isCollapse = ref(false);
/** 是否移动端视图 */
const isMobile = ref(false);
/** 移动端侧边栏是否可见 */
const mobileSidebarVisible = ref(false);

/** 当前用户名（兜底显示） */
const displayName = computed(() => userStore.username || "用户");

/** 疏导师沟通未读角标 */
const commUnread = ref(0);
const feedbackUnread = ref(0);
const appointmentUnread = ref(0);
const appointmentChatUnread = ref(0);
let unreadTimer: ReturnType<typeof setInterval> | null = null;

async function refreshUnread() {
  try {
    const [commRes, feedbackRes, appointmentRes, appointmentChatRes] = await Promise.all([
      getCommunicationUnreadCount(),
      getFeedbackUnreadCount(),
      getAppointmentUnreadCount(),
      getAppointmentCommunicationUnreadCount(),
    ]);
    if (commRes.code === 200 && commRes.data) commUnread.value = commRes.data.count;
    if (feedbackRes.code === 200 && feedbackRes.data) feedbackUnread.value = feedbackRes.data.count;
    if (appointmentRes.code === 200 && appointmentRes.data) appointmentUnread.value = appointmentRes.data.count;
    if (appointmentChatRes.code === 200 && appointmentChatRes.data) appointmentChatUnread.value = appointmentChatRes.data.count;
  } catch {
    // 拦截器已提示
  }
}

/** 侧边栏菜单项 */
const menuItems = [
  { path: "/user/home", icon: HomeFilled, label: "首页" },
  { path: "/user/chat", icon: ChatDotRound, label: "AI 对话疏导" },
  { path: "/user/appointment", icon: Calendar, label: "预约心理疏导师" },
  { path: "/user/checkin", icon: EditPen, label: "情绪打卡" },
  { path: "/user/contact", icon: ChatLineRound, label: "疏导师沟通" },
  { path: "/user/feedback", icon: Document, label: "案例反馈" },
  { path: "/user/assessment", icon: Document, label: "心理测评" },
  { path: "/user/trends", icon: TrendCharts, label: "历史趋势" },
  { path: "/user/profile", icon: User, label: "个人中心" },
];

/** 当前路由高亮 */
const activeMenu = computed(() => router.currentRoute.value.path);

/** 切换侧边栏折叠 */
function toggleCollapse() {
  if (isMobile.value) {
    mobileSidebarVisible.value = !mobileSidebarVisible.value;
  } else {
    isCollapse.value = !isCollapse.value;
  }
}

/** 关闭移动端侧边栏（点击遮罩或菜单跳转后调用） */
function closeMobileSidebar() {
  if (isMobile.value) {
    mobileSidebarVisible.value = false;
  }
}

/** 下拉菜单命令处理 */
function handleCommand(command: string) {
  switch (command) {
    case "profile":
      router.push("/user/profile");
      break;
    case "change-password":
      router.push("/user/change-password");
      break;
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

/** 检测窗口尺寸 */
function checkMobile() {
  isMobile.value = window.innerWidth < 768;
  if (!isMobile.value) {
    mobileSidebarVisible.value = false;
  }
}

onMounted(() => {
  checkMobile();
  window.addEventListener("resize", checkMobile);
  // 进入布局时从 localStorage 恢复用户状态
  userStore.restoreFromLocal();
  refreshUnread();
  unreadTimer = setInterval(refreshUnread, 20000);
});

onUnmounted(() => {
  window.removeEventListener("resize", checkMobile);
  if (unreadTimer) clearInterval(unreadTimer);
});
</script>

<template>
  <div class="layout-wrapper">
    <!-- 移动端遮罩 -->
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
          <div class="logo-area" @click="router.push('/user/home')">
            <AppBrand subtitle="心灵桥梁" />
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
                <el-dropdown-item command="profile">
                  <el-icon><User /></el-icon>个人主页
                </el-dropdown-item>
                <el-dropdown-item command="change-password">
                  <el-icon><Edit /></el-icon>修改密码
                </el-dropdown-item>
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
        <!-- 侧边栏 -->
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
            >
              <el-icon><component :is="item.icon" /></el-icon>
              <template #title>
                <span class="menu-label-row">
                  <span class="menu-label-text">{{ item.label }}</span>
                  <span
                    v-if="item.path === '/user/contact' && commUnread > 0"
                    class="menu-unread-badge"
                  >{{ commUnread > 99 ? '99+' : commUnread }}</span>
                  <span
                    v-if="item.path === '/user/feedback' && feedbackUnread > 0"
                    class="menu-unread-badge"
                  >{{ feedbackUnread > 99 ? '99+' : feedbackUnread }}</span>                  <span
                    v-if="item.path === '/user/appointment' && appointmentUnread + appointmentChatUnread > 0"
                    class="menu-unread-badge"
                  >{{ appointmentUnread + appointmentChatUnread > 99 ? '99+' : appointmentUnread + appointmentChatUnread }}</span>
                </span>
              </template>
            </el-menu-item>
          </el-menu>
        </el-aside>

        <!-- 主内容 -->
        <el-main class="layout-main">
          <router-view v-slot="{ Component }">
            <transition name="page-fade" mode="out-in">
              <component :is="Component" :key="$route.fullPath" />
            </transition>
          </router-view>
        </el-main>
      </el-container>
    </el-container>
    <AppointmentCallCenter role="user" />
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
