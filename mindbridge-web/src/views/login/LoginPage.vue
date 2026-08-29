<script setup lang="ts">
import { ref, onMounted } from "vue";
import { useRouter } from "vue-router";
import { ElMessage } from "element-plus";
import { User, Lock } from "@element-plus/icons-vue";
import { getCaptcha, login } from "@/api/user";
import { useUserStore } from "@/stores/user";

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
    ElMessage.error("验证码加载失败");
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
 * 表单校验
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
 * 提交登录
 */
async function handleLogin() {
  if (!validateForm()) return;

  loading.value = true;
  try {
    const res = await login({
      username: loginForm.value.username,
      password: loginForm.value.password,
      captchaUuid: captchaUuid.value,
      captchaCode: loginForm.value.captchaCode,
    });

    // 保存登录信息
    userStore.setUserInfo(res.data.token, res.data.username, res.data.role);

    ElMessage.success("登录成功！");

    // 根据角色跳转到对应端
    if (res.data.role === "counselor") {
      router.push("/counselor/home");
    } else if (res.data.role === "admin") {
      router.push("/admin");
    } else {
      router.push("/user/home");
    }
  } catch {
    // 登录失败时刷新验证码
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
  <div class="login-container">
    <div class="login-card">
      <!-- Logo 区域 -->
      <div class="logo-area">
        <div class="logo-icon">
          <svg width="56" height="56" viewBox="0 0 56 56" fill="none">
            <circle cx="28" cy="28" r="26" fill="#6C9BCF" opacity="0.15" />
            <circle cx="28" cy="28" r="18" fill="#7DCEA0" opacity="0.25" />
            <path d="M28 14 L28 22 M28 34 L28 42 M18 28 L24 28 M32 28 L38 28" stroke="#6C9BCF" stroke-width="2.5" stroke-linecap="round" opacity="0.6" />
            <circle cx="28" cy="28" r="6" fill="#6C9BCF" />
            <circle cx="28" cy="28" r="3" fill="white" />
          </svg>
        </div>
        <h1 class="logo-title">MindBridge</h1>
        <p class="logo-subtitle">心理疏导系统</p>
      </div>

      <!-- 温暖话语 -->
      <p class="tagline">每一次倾诉，都值得被聆听</p>

      <!-- 登录表单 -->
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
              @click="refreshCaptcha"
              title="点击刷新验证码"
            />
          </div>
        </el-form-item>

        <el-form-item>
          <el-button
            type="primary"
            size="large"
            class="login-btn"
            :loading="loading"
            @click="handleLogin"
          >
            登 录
          </el-button>
        </el-form-item>
      </el-form>

      <!-- 注册链接 -->
      <div class="register-link">
        没有账号？
        <router-link to="/register">前往注册</router-link>
      </div>
    </div>
  </div>
</template>

<style scoped>
.login-container {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #f0f4ff 0%, #e8f8ee 50%, #f5f0ff 100%);
  padding: 20px;
}

.login-card {
  width: 420px;
  max-width: 100%;
  background: rgba(255, 255, 255, 0.95);
  backdrop-filter: blur(10px);
  border-radius: 16px;
  padding: 40px 36px 32px;
  box-shadow:
    0 8px 32px rgba(108, 155, 207, 0.12),
    0 2px 8px rgba(0, 0, 0, 0.04);
  transition: box-shadow 0.3s ease;
}

.login-card:hover {
  box-shadow:
    0 12px 40px rgba(108, 155, 207, 0.18),
    0 4px 12px rgba(0, 0, 0, 0.06);
}

.logo-area {
  text-align: center;
  margin-bottom: 8px;
}

.logo-icon {
  margin-bottom: 12px;
}

.logo-title {
  font-size: 28px;
  font-weight: 700;
  color: #4a7fb5;
  letter-spacing: 2px;
  margin-bottom: 4px;
}

.logo-subtitle {
  font-size: 14px;
  color: #8ab4d4;
  letter-spacing: 4px;
}

.tagline {
  text-align: center;
  font-size: 14px;
  color: #7DCEA0;
  margin: 16px 0 28px;
  padding: 10px 0;
  border-top: 1px solid #eef3f7;
  border-bottom: 1px solid #eef3f7;
  letter-spacing: 1px;
}

.login-form {
  margin-bottom: 8px;
}

:deep(.el-form-item__label) {
  font-size: 14px;
  color: #555;
  font-weight: 500;
  padding-bottom: 4px;
}

:deep(.el-input__wrapper) {
  border-radius: 8px;
  box-shadow: 0 0 0 1px #e0e8f0 inset;
  transition: box-shadow 0.2s ease;
}

:deep(.el-input__wrapper:hover) {
  box-shadow: 0 0 0 1px #b8cce0 inset;
}

:deep(.el-input__wrapper.is-focus) {
  box-shadow: 0 0 0 2px #6C9BCF inset;
}

.captcha-row {
  display: flex;
  align-items: center;
  gap: 12px;
  width: 100%;
}

.captcha-input {
  flex: 1;
}

.captcha-img {
  height: 40px;
  width: 120px;
  border-radius: 6px;
  cursor: pointer;
  border: 1px solid #e0e8f0;
  flex-shrink: 0;
  transition: opacity 0.2s;
}

.captcha-img:hover {
  opacity: 0.8;
}

.login-btn {
  width: 100%;
  border-radius: 8px;
  font-size: 16px;
  letter-spacing: 4px;
  height: 44px;
  background: linear-gradient(135deg, #6C9BCF 0%, #7DCEA0 100%);
  border: none;
  transition: opacity 0.2s, transform 0.1s;
}

.login-btn:hover {
  opacity: 0.92;
  transform: translateY(-1px);
}

.login-btn:active {
  transform: translateY(0);
}

.register-link {
  text-align: center;
  font-size: 14px;
  color: #888;
}

.register-link a {
  color: #6C9BCF;
  text-decoration: none;
  font-weight: 500;
  margin-left: 2px;
}

.register-link a:hover {
  color: #4a7fb5;
  text-decoration: underline;
}
</style>
