import { createRouter, createWebHistory } from "vue-router";
import HomeView from "@/views/home/HomeView.vue";
import { useUserStore } from "@/stores/user";

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    { path: "/", redirect: "/home" },
    { path: "/login", name: "Login", component: () => import("@/views/login/LoginPage.vue"), meta: { title: "登录 - MindBridge" } },
    { path: "/register", name: "Register", component: () => import("@/views/register/RegisterPage.vue"), meta: { title: "注册 - MindBridge" } },
    { path: "/home", name: "Home", component: HomeView, meta: { title: "MindBridge 心灵桥梁" } },
    // ===== 来访者端 =====
    { path: "/user", component: () => import("@/views/layout/MainLayout.vue"), meta: { requiresAuth: true, role: "user" }, children: [
      { path: "home", name: "UserHome", component: () => import("@/views/user/HomeDashboard.vue"), meta: { title: "首页 - MindBridge" } },
      { path: "chat", name: "UserChat", component: () => import("@/views/user/ChatView.vue"), meta: { title: "AI 对话疏导 - MindBridge" } },
      { path: "checkin", name: "UserCheckin", component: () => import("@/views/user/CheckinView.vue"), meta: { title: "情绪打卡 - MindBridge" } },
      { path: "assessment", name: "UserAssessment", component: () => import("@/views/user/AssessmentListView.vue"), meta: { title: "心理测评 - MindBridge" } },
      { path: "assessment/:scaleType", name: "AssessmentQuestion", component: () => import("@/views/user/AssessmentQuestionView.vue"), meta: { title: "测评答题 - MindBridge" } },
      { path: "assessment/result/:id", name: "AssessmentResult", component: () => import("@/views/user/AssessmentResultView.vue"), meta: { title: "测评结果 - MindBridge" } },
      { path: "assessment/history/:scaleType", name: "AssessmentHistory", component: () => import("@/views/user/AssessmentHistoryView.vue"), meta: { title: "测评历史 - MindBridge" } },
      { path: "trends", name: "UserTrends", component: () => import("@/views/user/TrendsView.vue"), meta: { title: "历史趋势 - MindBridge" } },
      { path: "contact", name: "UserContact", component: () => import("@/views/user/ContactCenterView.vue"), meta: { title: "疏导师沟通 - MindBridge" } },
      { path: "feedback", name: "UserCaseFeedback", component: () => import("@/views/user/CaseFeedbackView.vue"), meta: { title: "案例反馈 - MindBridge" } },
{ path: "profile", name: "UserProfile", component: () => import("@/views/user/ProfileView.vue"), meta: { title: "个人中心 - MindBridge" } },
      { path: "change-password", name: "UserChangePassword", component: () => import("@/views/user/HomeDashboard.vue"), meta: { title: "修改密码 - MindBridge" } },
      { path: "", redirect: "home" },
    ]},
    // ===== 心理疏导师端 =====
    { path: "/counselor", component: () => import("@/views/counselor/CounselorLayout.vue"), meta: { requiresAuth: true, role: "counselor" }, children: [
      { path: "home", name: "CounselorHome", component: () => import("@/views/counselor/AlertWorkbench.vue"), meta: { title: "预警工作台 - MindBridge" } },
      { path: "session/:id", name: "CounselorSession", component: () => import("@/views/counselor/SessionView.vue"), meta: { title: "脱敏会话查看 - MindBridge" } },
      { path: "followup", name: "CounselorFollowUp", component: () => import("@/views/counselor/FollowUpWorkbench.vue"), meta: { title: "人工跟进 - MindBridge" } },
      { path: "feedback", name: "CounselorCaseFeedback", component: () => import("@/views/counselor/FeedbackWorkbench.vue"), meta: { title: "案例标注反馈 - MindBridge" } },
{ path: "session", name: "CounselorSessionList", component: () => import("@/views/counselor/SessionView.vue"), meta: { title: "脱敏会话查看 - MindBridge" } },
      { path: "", redirect: "home" },
    ]},
  ],
});

const DEFAULT_TITLE = "MindBridge 心灵桥梁";

/** 根据角色返回其对应端首页 */
function roleHome(role: string): string {
  if (role === "counselor") return "/counselor/home";
  if (role === "admin") return "/counselor/home";
  return "/user/home";
}

/**
 * 判断 JWT 是否已过期（解析 payload 中的 exp 字段）
 * 解析失败时不视为过期，交给后端 401 拦截器兜底
 */
function isTokenExpired(token: string | undefined): boolean {
  if (!token) return false;
  try {
    const parts = token.split(".");
    if (parts.length !== 3) return true;
    const payloadPart = parts[1];
    if (!payloadPart) return true;
    const payload = JSON.parse(atob(payloadPart));
    if (typeof payload.exp === "number") {
      return payload.exp * 1000 < Date.now();
    }
  } catch {
    // 无法解析的 token 视为无效
    return true;
  }
  return false;
}

router.beforeEach((to, _from, next) => {
  const userStore = useUserStore();
  userStore.restoreFromLocal();

  const token = userStore.token;

  // 存在 token 但已过期：清除本地登录态
  if (token && isTokenExpired(token)) {
    userStore.clearUserInfo();
  }

  // 需要登录的页面：没有有效 token 一律重定向到 /login，并记录来源页
  if (to.meta.requiresAuth) {
    if (!userStore.token) {
      next({ path: "/login", query: { redirect: to.fullPath } });
      return;
    }
    // 角色守卫：来访者端仅 user 可进，疏导师端仅 counselor 可进
    const requiredRole = to.meta.role as string | undefined;
    const adminAccessingCounselor = requiredRole === "counselor" && userStore.role === "admin";
    if (requiredRole && userStore.role !== requiredRole && !adminAccessingCounselor) {
      next(roleHome(userStore.role || "user"));
      return;
    }
  }

  // 注意：不再根据 localStorage 残留 token 自动放行 /login，
  // 登录页必须通过后端验证（填写账号密码）后才能进入系统。

  document.title = to.meta?.title ? (to.meta.title as string) : DEFAULT_TITLE;
  next();
});

router.afterEach((to) => {
  document.title = to.meta?.title ? (to.meta.title as string) : DEFAULT_TITLE;
});

export default router;

