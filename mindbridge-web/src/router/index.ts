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
      meta: { title: "\u767B\u5F55 - MindBridge" },
    },
    {
      path: "/register",
      name: "Register",
      component: RegisterPage,
      meta: { title: "\u6CE8\u518C - MindBridge" },
    },
    {
      path: "/home",
      name: "Home",
      component: HomeView,
      meta: { title: "MindBridge \u5FC3\u7075\u6865\u6881" },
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
          meta: { title: "\u9996\u9875 - MindBridge" },
        },
        {
          path: "chat",
          name: "UserChat",
          component: () => import("@/views/user/ChatView.vue"),
          meta: { title: "AI \u5BF9\u8BDD\u758F\u5BFC - MindBridge" },
        },
        {
          path: "checkin",
          name: "UserCheckin",
          component: () => import("@/views/user/CheckinView.vue"),
          meta: { title: "\u60C5\u7EEA\u6253\u5361 - MindBridge" },
        },
        {
          path: "assessment",
          name: "UserAssessment",
          component: () => import("@/views/user/AssessmentListView.vue"),
          meta: { title: "\u5FC3\u7406\u6D4B\u8BC4 - MindBridge" },
        },
        {
          path: "assessment/:scaleType",
          name: "AssessmentQuestion",
          component: () => import("@/views/user/AssessmentQuestionView.vue"),
          meta: { title: "\u6D4B\u8BC4\u7B54\u9898 - MindBridge" },
        },
        {
          path: "assessment/result/:id",
          name: "AssessmentResult",
          component: () => import("@/views/user/AssessmentResultView.vue"),
          meta: { title: "\u6D4B\u8BC4\u7ED3\u679C - MindBridge" },
        },
        {
          path: "assessment/history/:scaleType",
          name: "AssessmentHistory",
          component: () => import("@/views/user/AssessmentHistoryView.vue"),
          meta: { title: "\u6D4B\u8BC4\u5386\u53F2 - MindBridge" },
        },
        {
          path: "trends",
          name: "UserTrends",
          component: () => import("@/views/user/HomeDashboard.vue"),
          meta: { title: "\u5386\u53F2\u8D8B\u52BF - MindBridge" },
        },
        {
          path: "profile",
          name: "UserProfile",
          component: () => import("@/views/user/HomeDashboard.vue"),
          meta: { title: "\u4E2A\u4EBA\u4E2D\u5FC3 - MindBridge" },
        },
        {
          path: "change-password",
          name: "UserChangePassword",
          component: () => import("@/views/user/HomeDashboard.vue"),
          meta: { title: "\u4FEE\u6539\u5BC6\u7801 - MindBridge" },
        },
        { path: "", redirect: "home" },
      ],
    },
  ],
});

/** \u9ED8\u8BA4\u6807\u9898 */
const DEFAULT_TITLE = "MindBridge \u5FC3\u7075\u6865\u6881";

// \u5168\u5C40\u8DEF\u7531\u524D\u7F6E\u5B88\u536B\uFF1A\u52A8\u6001\u8BBE\u7F6E\u9875\u9762\u6807\u9898
router.beforeEach((to, _from, next) => {
  const routeTitle = to.meta?.title;
  document.title = routeTitle
    ? (routeTitle as string)
    : DEFAULT_TITLE;
  next();
});

// \u5168\u5C40\u8DEF\u7531\u540E\u7F6E\u5B88\u536B\uFF1A\u515C\u5E95\u786E\u4FDD\u6807\u9898\u4E0D\u88AB\u9057\u6F0F
router.afterEach((to) => {
  const routeTitle = to.meta?.title;
  document.title = routeTitle
    ? (routeTitle as string)
    : DEFAULT_TITLE;
});

export default router;