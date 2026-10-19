<script setup lang="ts">
import { ref, onMounted } from "vue";
import { useRouter } from "vue-router";
import { ElMessage } from "element-plus";
import { User, Lock } from "@element-plus/icons-vue";
import { getCaptcha } from "@/api/user";
import { useUserStore } from "@/stores/user";
import { getRoleHome } from "@/config/roles";
import AppBrand from "@/components/common/AppBrand.vue";

const router = useRouter();
const userStore = useUserStore();

// ---- 表单数据 ----
const loginForm = ref({
  username: "",
  password: "",
  captchaCode: "",
});

/** 验证码 UUID（登录时提交） */
const captchaUuid = ref("");

/** 验证码图片 Base64 */
const captchaImage = ref("");

/** 是否正在登录提交中 */
const loading = ref(false);

/**
 * 加载图形验证码
 */
async function loadCaptcha() {
  try {
    const res = await getCaptcha();
    captchaUuid.value = res.data.uuid;
    captchaImage.value = `data:image/png;base64,${res.data.image}`;
  } catch {
    ElMessage.error("验证码加载失败，请确认后端服务已启动");
  }
}

/**
 * 刷新验证码
 */
function refreshCaptcha() {
  loginForm.value.captchaCode = "";
  loadCaptcha();
}

/**
 * 表单校验：账号 / 密码 / 验证码任一为空则拦截，不发起请求、不跳转
 */
function validateForm(): boolean {
  if (!loginForm.value.username.trim()) {
    ElMessage.warning("请输入账号");
    return false;
  }
  if (!loginForm.value.password.trim()) {
    ElMessage.warning("请输入密码");
    return false;
  }
  if (!loginForm.value.captchaCode.trim()) {
    ElMessage.warning("请输入验证码");
    return false;
  }
  return true;
}

/**
 * 提交登录：
 * 1. 先做本地表单校验（空字段直接拦截）
 * 2. 再调用后端 /api/user/login，只有 code===200 且返回 token 才算成功
 * 3. 保存 token 后才跳转到目标页；失败提示并刷新验证码
 */
async function handleLogin() {
  if (!validateForm()) return;
  if (loading.value) return;

  loading.value = true;
  try {
    const result = await userStore.login({
      username: loginForm.value.username,
      password: loginForm.value.password,
      captchaUuid: captchaUuid.value,
      captchaCode: loginForm.value.captchaCode,
    });

    if (!result.ok) {
      // 失败：刷新验证码（错误提示已由 axios 拦截器统一处理）
      refreshCaptcha();
      return;
    }

    ElMessage.success("登录成功！");

    // 优先跳转到访问前被拦截的目标页，否则按角色进入对应端
    const redirect = (router.currentRoute.value.query.redirect as string) || "";
    if (redirect && redirect.startsWith("/")) {
      router.push(redirect);
    } else {
      router.push(getRoleHome(userStore.role));
    }
  } catch {
    refreshCaptcha();
  } finally {
    loading.value = false;
  }
}

/** 页面挂载时加载验证码 */
onMounted(() => {
  loadCaptcha();
});
</script>
<template>
  <div class="mb-auth-shell">
    <aside class="mb-auth-brand">
      <AppBrand subtitle="心理支持系统" />

      <div class="mb-auth-copy">
        <p class="mb-auth-kicker">私密 · 安静 · 随时可用</p>
        <h1 class="mb-auth-title">一个可以慢一点说话的地方。</h1>
        <p class="mb-auth-desc">
          不必整理好所有情绪才开始。记录、对话或测评，都可以从此刻最真实的状态出发。
        </p>
        <div class="mb-auth-points">
          <div class="mb-auth-point"><span>01</span>对话内容按隐私边界保存</div>
          <div class="mb-auth-point"><span>02</span>高风险时优先连接专业援助</div>
          <div class="mb-auth-point"><span>03</span>AI 陪伴不替代医疗诊断</div>
        </div>
      </div>

      <p class="mb-auth-brand-footer">
        MindBridge 心灵桥梁<br />
        为日常情绪支持提供一个清晰、可信的入口。
      </p>
    </aside>

    <main class="mb-auth-form-panel">
      <div class="mb-auth-form-wrap">
        <AppBrand class="mb-auth-mobile-brand" subtitle="心理支持系统" />

        <div class="mb-auth-form-head">
          <p class="form-kicker">登录</p>
          <h1>欢迎回来</h1>
          <p>使用你的账号继续进入对应工作台。</p>
        </div>

        <p class="mb-auth-form-note">
          同一入口会根据账号角色进入来访者端、疏导师端或管理端。
        </p>

        <el-form
          :model="loginForm"
          label-position="top"
          class="login-form"
          @keyup.enter="handleLogin"
        >
          <el-form-item label="账号">
            <el-input
              v-model="loginForm.username"
              placeholder="请输入账号"
              :prefix-icon="User"
              clearable
              size="large"
            />
          </el-form-item>

          <el-form-item label="密码">
            <el-input
              v-model="loginForm.password"
              type="password"
              placeholder="请输入密码"
              :prefix-icon="Lock"
              show-password
              clearable
              size="large"
            />
          </el-form-item>

          <el-form-item label="验证码">
            <div class="captcha-row">
              <el-input
                v-model="loginForm.captchaCode"
                placeholder="请输入验证码"
                maxlength="4"
                size="large"
                class="captcha-input"
              />
              <img
                v-if="captchaImage"
                :src="captchaImage"
                alt="验证码"
                class="captcha-img"
                title="点击刷新验证码"
                @click="refreshCaptcha"
              />
            </div>
          </el-form-item>

          <el-form-item class="submit-item">
            <el-button
              type="primary"
              size="large"
              class="mb-auth-submit"
              :loading="loading"
              @click="handleLogin"
            >
              登录
            </el-button>
          </el-form-item>
        </el-form>

        <p class="mb-auth-switch">
          还没有账号？
          <router-link to="/register">创建账号</router-link>
        </p>
      </div>
    </main>
  </div>
</template>

<style scoped>
.mb-auth-brand :deep(.app-brand-copy strong) {
  color: #f8fbf9;
}

.mb-auth-brand :deep(.app-brand-copy small) {
  color: #9fbab2;
}

.mb-auth-brand :deep(.app-brand-mark) {
  color: var(--mb-primary-dark);
  background: #eef6f2;
}
.form-kicker {
  margin: 0 0 8px;
  color: var(--mb-primary);
  font-size: 13px;
  font-weight: 650;
  letter-spacing: 1px;
}

.login-form {
  margin-bottom: 0;
}

.login-form :deep(.el-form-item) {
  margin-bottom: 20px;
}

.login-form :deep(.el-form-item__label) {
  padding-bottom: 7px;
  font-size: 14px;
}

.login-form :deep(.el-input__wrapper) {
  min-height: 44px;
}

.captcha-row {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 132px;
  align-items: center;
  gap: 10px;
  width: 100%;
}

.captcha-input {
  width: 100%;
  min-width: 0;
}

.captcha-input :deep(.el-input__wrapper) {
  width: 100%;
}

.captcha-img {
  display: block;
  width: 132px;
  height: 44px;
  padding: 2px;
  border: 1px solid var(--mb-border);
  border-radius: var(--mb-radius-sm);
  background: #fff;
  cursor: pointer;
  object-fit: contain;
}

.submit-item {
  margin-top: 6px;
  margin-bottom: 0 !important;
}

.submit-item :deep(.el-form-item__content) {
  display: block;
}

@media (max-width: 480px) {
  .captcha-row {
    grid-template-columns: minmax(0, 1fr) 112px;
  }

  .captcha-img {
    width: 112px;
  }
}
</style>