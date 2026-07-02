import { createRouter, createWebHistory } from "vue-router";
import HomeView from "@/views/home/HomeView.vue";
import AssessmentListView from "@/views/user/AssessmentListView.vue";
import AssessmentQuestionView from "@/views/user/AssessmentQuestionView.vue";
import AssessmentResultView from "@/views/user/AssessmentResultView.vue";
import AssessmentHistoryView from "@/views/user/AssessmentHistoryView.vue";
import LoginPage from "@/views/login/LoginPage.vue";
import RegisterPage from "@/views/register/RegisterPage.vue";

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    {
      path: "/",
      redirect: "/home",
    },
    {
      path: "/login",
      name: "Login",
      component: LoginPage,
      meta: { title: "登录 - MindBridge" },
    },
    {
      path: "/register",
      name: "Register",
      component: RegisterPage,
      meta: { title: "注册 - MindBridge" },
    },
    {
      path: "/home",
      name: "Home",
      component: HomeView,
      meta: { title: "MindBridge 心灵桥梁" },
    },
    {
      path: "/user",
      component: () => import("@/views/layout/MainLayout.vue"),
      meta: { requiresAuth: true },
      children: [
        {
          path: "home",
          name: "UserHome",
          component: () => import("@/views/user/HomeDashboard.vue"),
          meta: { title: "首页 - MindBridge" },
        },
        {
          path: "chat",
          name: "UserChat",
          component: () => import("@/views/user/HomeDashboard.vue"),
          meta: { title: "AI 对话疏导 - MindBridge" },
        },
        {
          path: "checkin",
          name: "UserCheckin",
          component: () => import("@/views/user/CheckinView.vue"),
          meta: { title: "情绪打卡 - MindBridge" },
        },
        {
          path: "assessment",
          name: "UserAssessment",
          component: () => import("@/views/user/AssessmentListView.vue"),
          meta: { title: "心理测评 - MindBridge" },
        },
        {
          path: "assessment/:scaleType",
          name: "AssessmentQuestion",
          component: () => import("@/views/user/AssessmentQuestionView.vue"),
          meta: { title: "测评答题 - MindBridge" },
        },
        {
          path: "assessment/result/:id",
          name: "AssessmentResult",
          component: () => import("@/views/user/AssessmentResultView.vue"),
          meta: { title: "测评结果 - MindBridge" },
        },
        {
          path: "assessment/history/:scaleType",
          name: "AssessmentHistory",
          component: () => import("@/views/user/AssessmentHistoryView.vue"),
          meta: { title: "测评历史 - MindBridge" },
        },
        {
          path: "trends",
          name: "UserTrends",
          component: () => import("@/views/user/HomeDashboard.vue"),
          meta: { title: "历史趋势 - MindBridge" },
        },
        {
          path: "profile",
          name: "UserProfile",
          component: () => import("@/views/user/HomeDashboard.vue"),
          meta: { title: "个人中心 - MindBridge" },
        },
        {
          path: "change-password",
          name: "UserChangePassword",
          component: () => import("@/views/user/HomeDashboard.vue"),
          meta: { title: "修改密码 - MindBridge" },
        },
        { path: "", redirect: "home" },
      ],
    },
  ],
});

// 全局路由守卫：动态设置页面标题
router.beforeEach((to, _from, next) => {
  if (to.meta && to.meta.title) {
    document.title = to.meta.title as string;
  }
  next();
});

export default router;
