<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from "vue";
import { useRouter } from "vue-router";
import { Avatar, Collection, DataAnalysis, DataBoard, DocumentChecked, Expand, Fold, Notebook, Setting, SwitchButton, Tickets, User, UserFilled } from "@element-plus/icons-vue";
import { ElMessageBox } from "element-plus";
import { useUserStore } from "@/stores/user";
import AppBrand from "@/components/common/AppBrand.vue";

const router = useRouter();
const userStore = useUserStore();
const isCollapse = ref(false);
const isMobile = ref(false);
const mobileSidebarVisible = ref(false);
const displayName = computed(() => userStore.username || "管理员");
const menuItems = [
  { path: "/admin/dashboard", icon: DataBoard, label: "管理总览" },
  { path: "/admin/users", icon: User, label: "来访者管理" },
  { path: "/admin/counselors", icon: UserFilled, label: "疏导师管理" },
  { path: "/admin/logs", icon: Notebook, label: "操作日志" },
  { path: "/admin/alerts", icon: Tickets, label: "预警监管" },
  { path: "/admin/assessment-questions", icon: DocumentChecked, label: "测评题库" },
  { path: "/admin/knowledge", icon: Collection, label: "知识库" },
  { path: "/admin/reports", icon: DataAnalysis, label: "运营报表" },
  { path: "/admin/settings", icon: Setting, label: "系统配置" },
];
const activeMenu = computed(() => router.currentRoute.value.path);

function toggleCollapse() { if (isMobile.value) mobileSidebarVisible.value = !mobileSidebarVisible.value; else isCollapse.value = !isCollapse.value; }
function closeMobileSidebar() { if (isMobile.value) mobileSidebarVisible.value = false; }
function checkMobile() { isMobile.value = window.innerWidth < 768; if (!isMobile.value) mobileSidebarVisible.value = false; }
async function handleCommand(command: string) {
  if (command !== "logout") return;
  try {
    await ElMessageBox.confirm("确定要退出管理端吗？", "提示", { confirmButtonText: "退出", cancelButtonText: "取消", type: "warning" });
    userStore.logout();
  } catch { /* 用户取消 */ }
}
onMounted(() => { checkMobile(); window.addEventListener("resize", checkMobile); userStore.restoreFromLocal(); });
onUnmounted(() => window.removeEventListener("resize", checkMobile));
</script>
<template>
  <div class="admin-shell">
    <div v-if="isMobile && mobileSidebarVisible" class="mobile-overlay" @click="closeMobileSidebar" />
    <el-container class="admin-container">
      <el-header class="admin-header">
        <div class="header-left">
          <button class="collapse-btn" aria-label="展开或收起侧边栏" @click="toggleCollapse"><el-icon :size="20"><Fold v-if="!isCollapse || isMobile" /><Expand v-else /></el-icon></button>
          <div class="brand" @click="router.push('/admin/dashboard')">
            <AppBrand subtitle="管理控制台" />
          </div>
        </div>
        <el-dropdown trigger="click" @command="handleCommand">
          <span class="admin-user"><el-avatar :size="32" class="admin-avatar"><el-icon><Avatar /></el-icon></el-avatar><span>{{ displayName }}</span></span>
          <template #dropdown><el-dropdown-menu><el-dropdown-item command="logout"><el-icon><SwitchButton /></el-icon>退出登录</el-dropdown-item></el-dropdown-menu></template>
        </el-dropdown>
      </el-header>
      <el-container class="admin-body">
        <el-aside :width="isCollapse && !isMobile ? '60px' : '204px'" :class="['admin-aside', isMobile ? 'is-mobile' : '', mobileSidebarVisible ? 'mobile-open' : '']">
          <el-menu :default-active="activeMenu" :collapse="isCollapse && !isMobile" :collapse-transition="false" router class="admin-menu" @select="closeMobileSidebar">
            <el-menu-item v-for="item in menuItems" :key="item.path" :index="item.path"><el-icon><component :is="item.icon" /></el-icon><template #title>{{ item.label }}</template></el-menu-item>
            <div class="menu-divider" />
          </el-menu>
          <div v-if="!isCollapse || isMobile" class="aside-tip"><span>ADMIN CONSOLE</span><small>数据治理与运营监管</small></div>
        </el-aside>
        <el-main class="admin-main"><router-view v-slot="{ Component }">
            <transition name="page-fade" mode="out-in">
              <component :is="Component" :key="$route.fullPath" />
            </transition>
          </router-view></el-main>
      </el-container>
    </el-container>
  </div>
</template>
<style scoped>
.admin-shell {
  height: 100vh;
  overflow: hidden;
  background: var(--mb-bg);
}

.admin-container,
.admin-body {
  height: 100%;
}

.admin-header {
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

.brand {
  display: flex;
  align-items: center;
  cursor: pointer;
}

.admin-user {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 5px 10px;
  border-radius: var(--mb-radius-sm);
  color: var(--mb-text-secondary);
  cursor: pointer;
  transition: background-color var(--mb-motion);
}

.admin-user:hover {
  background: var(--mb-surface-muted);
}

.admin-avatar {
  color: #fffdf9;
  background: var(--mb-primary);
}

.admin-body {
  height: calc(100vh - var(--mb-header-height));
}

.admin-aside {
  position: relative;
  overflow: hidden;
  background: var(--mb-sidebar);
  border-right: 1px solid #102c28;
  transition: width var(--mb-motion);
}

.admin-menu {
  height: 100%;
  padding: 10px 8px;
  border-right: 0;
  background: transparent;
}

.admin-menu:not(.el-menu--collapse) {
  width: 224px;
}

.admin-menu .el-menu-item {
  height: 42px;
  margin: 3px 0;
  border-radius: var(--mb-radius-sm);
  color: var(--mb-sidebar-text);
  font-size: 14px;
  line-height: 42px;
  transition:
    color var(--mb-motion),
    background-color var(--mb-motion);
}

.admin-menu .el-menu-item:hover {
  color: #fff;
  background: rgba(255, 255, 255, 0.065);
}

.admin-menu .el-menu-item.is-active {
  color: #fff;
  background: rgba(126, 176, 159, 0.16);
  box-shadow: inset 3px 0 #8db8a9;
}

.admin-menu .el-icon {
  font-size: 17px;
}

.menu-divider {
  height: 1px;
  margin: 14px 14px;
  background: rgba(255, 255, 255, 0.08);
}

.aside-tip {
  position: absolute;
  right: 18px;
  bottom: 18px;
  left: 18px;
  padding-top: 12px;
  border-top: 1px solid rgba(255, 255, 255, 0.08);
}

.aside-tip span {
  display: block;
  color: #91b9ac;
  font-size: 13px;
  letter-spacing: 1.6px;
}

.aside-tip small {
  display: block;
  margin-top: 4px;
  color: #738d85;
  font-size: 13px;
}

.admin-main {
  padding: 26px;
  overflow-y: auto;
  background: var(--mb-bg);
}

.mobile-overlay {
  position: fixed;
  inset: 0;
  z-index: 999;
  background: rgba(23, 58, 53, 0.38);
}

@media (max-width: 768px) {
  .admin-header {
    padding: 0 12px;
  }

  .admin-aside {
    position: fixed;
    top: var(--mb-header-height);
    bottom: 0;
    left: 0;
    z-index: 1000;
    transform: translateX(-100%);
    transition: transform var(--mb-motion);
  }

  .admin-aside.mobile-open {
    transform: translateX(0);
  }

  .admin-main {
    padding: 18px 16px 24px;
  }

  .admin-user > span {
    display: none;
  }

  :deep(.app-brand-copy small) {
    display: none;
  }
}

/* Editorial workbench layout */
.admin-header { border-bottom-color: var(--mb-border-strong); box-shadow: none !important; }
.collapse-btn { border-radius: 2px !important; }
.admin-user { border-radius: 2px !important; }
.admin-avatar { border-radius: 3px !important; }
.admin-aside { background: var(--mb-sidebar) !important; }
.admin-menu { padding: 8px 0 !important; }
.admin-menu:not(.el-menu--collapse) { width: 204px !important; }
.admin-menu .el-menu-item { height: 38px !important; margin: 0 !important; padding-left: 16px !important; border-left: 2px solid transparent; border-radius: 0 !important; color: var(--mb-sidebar-text) !important; font-size: 13px !important; line-height: 38px !important; background: transparent !important; box-shadow: none !important; }
.admin-menu .el-menu-item:hover { color: #fff !important; background: rgba(255, 255, 255, 0.045) !important; }
.admin-menu .el-menu-item.is-active { color: #fff !important; background: transparent !important; border-left-color: #9ec0b4; box-shadow: none !important; font-weight: 620 !important; }
.admin-menu .el-icon { font-size: 15px !important; }
.admin-main { padding: 24px !important; }
@media (max-width: 768px) { .admin-aside { width: 204px !important; } .admin-main { padding: 18px 14px 24px !important; } }
</style>