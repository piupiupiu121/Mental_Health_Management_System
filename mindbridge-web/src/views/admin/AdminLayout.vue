<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from "vue";
import { useRouter } from "vue-router";
import { Avatar, Collection, DataAnalysis, DataBoard, DocumentChecked, Expand, Fold, Notebook, Setting, SwitchButton, Tickets, User, UserFilled } from "@element-plus/icons-vue";
import { ElMessageBox } from "element-plus";
import { useUserStore } from "@/stores/user";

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
            <div class="brand-mark">MB</div><div><strong>MindBridge</strong><span>管理控制台</span></div>
          </div>
        </div>
        <el-dropdown trigger="click" @command="handleCommand">
          <span class="admin-user"><el-avatar :size="32" class="admin-avatar"><el-icon><Avatar /></el-icon></el-avatar><span>{{ displayName }}</span></span>
          <template #dropdown><el-dropdown-menu><el-dropdown-item command="logout"><el-icon><SwitchButton /></el-icon>退出登录</el-dropdown-item></el-dropdown-menu></template>
        </el-dropdown>
      </el-header>
      <el-container class="admin-body">
        <el-aside :width="isCollapse && !isMobile ? '64px' : '224px'" :class="['admin-aside', isMobile ? 'is-mobile' : '', mobileSidebarVisible ? 'mobile-open' : '']">
          <el-menu :default-active="activeMenu" :collapse="isCollapse && !isMobile" :collapse-transition="false" router class="admin-menu" @select="closeMobileSidebar">
            <el-menu-item v-for="item in menuItems" :key="item.path" :index="item.path"><el-icon><component :is="item.icon" /></el-icon><template #title>{{ item.label }}</template></el-menu-item>
            <div class="menu-divider" />
          </el-menu>
          <div v-if="!isCollapse || isMobile" class="aside-tip"><span>ADMIN CONSOLE</span><small>数据治理与运营监管</small></div>
        </el-aside>
        <el-main class="admin-main"><router-view :key="$route.fullPath" /></el-main>
      </el-container>
    </el-container>
  </div>
</template>
<style scoped>
.admin-shell{height:100vh;overflow:hidden;background:var(--mb-bg)}.admin-container,.admin-body{height:100%}.admin-header{display:flex;align-items:center;justify-content:space-between;height:60px;padding:0 20px;background:#fff;border-bottom:1px solid #eaf0f5;box-shadow:0 1px 5px rgba(31,65,99,.04);z-index:100}.header-left{display:flex;align-items:center;gap:12px}.collapse-btn{display:flex;align-items:center;justify-content:center;width:36px;height:36px;border:0;border-radius:8px;background:transparent;color:#60758c;cursor:pointer}.collapse-btn:hover{background:#eef5fb;color:#3978b8}.brand{display:flex;align-items:center;gap:10px;cursor:pointer}.brand-mark{width:34px;height:34px;border-radius:10px;display:flex;align-items:center;justify-content:center;color:#fff;font-size:13px;font-weight:800;background:linear-gradient(135deg,var(--mb-primary-dark),var(--mb-secondary));box-shadow:0 5px 14px rgba(49,95,140,.22)}.brand strong{display:block;color:#243b53;font-size:16px;line-height:1.1}.brand span{display:block;margin-top:2px;color:#8a9aac;font-size:11px;letter-spacing:1.5px}.admin-user{display:flex;align-items:center;gap:8px;padding:5px 10px;border-radius:10px;color:#425a73;cursor:pointer}.admin-user:hover{background:#f0f6fb}.admin-avatar{background:linear-gradient(135deg,var(--mb-primary-dark),var(--mb-secondary))}.admin-body{height:calc(100vh - 60px)}.admin-aside{position:relative;overflow:hidden;background:var(--mb-sidebar);border-right:1px solid #0f2032;transition:width .25s ease}.admin-menu{height:100%;border-right:0;background:transparent}.admin-menu:not(.el-menu--collapse){width:224px}.admin-menu .el-menu-item{height:46px;line-height:46px;margin:3px 10px;border-radius:9px;color:#aebfd1}.admin-menu .el-menu-item:hover{background:rgba(255,255,255,.07);color:#fff}.admin-menu .el-menu-item.is-active{color:#fff;background:linear-gradient(90deg,rgba(90,168,164,.28),rgba(79,137,196,.18));box-shadow:inset 3px 0 #67c4ba}.admin-menu .el-icon{font-size:18px}.menu-divider{height:1px;margin:14px 18px;background:rgba(255,255,255,.08)}.aside-tip{position:absolute;left:18px;right:18px;bottom:18px;padding-top:12px;border-top:1px solid rgba(255,255,255,.08)}.aside-tip span{display:block;color:#6fc4bd;font-size:10px;letter-spacing:1.8px}.aside-tip small{display:block;margin-top:4px;color:#71859a;font-size:11px}.admin-main{padding:24px;overflow-y:auto;background:var(--mb-bg)}.mobile-overlay{position:fixed;inset:0;z-index:999;background:rgba(12,28,44,.42);backdrop-filter:blur(2px)}@media(max-width:768px){.admin-header{padding:0 12px}.brand span{display:none}.admin-aside{position:fixed;top:60px;bottom:0;left:0;z-index:1000;transform:translateX(-100%);transition:transform .25s ease}.admin-aside.mobile-open{transform:translateX(0)}.admin-main{padding:16px}.admin-user>span{display:none}}
</style>