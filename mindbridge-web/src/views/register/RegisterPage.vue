<script setup lang="ts">
import { ref } from "vue";
import { useRouter } from "vue-router";
import { ElMessage } from "element-plus";
import { User, Lock, Iphone, Message } from "@element-plus/icons-vue";
import { register, sendEmailCode } from "@/api/user";

const router = useRouter();

// ---- 表单数据 ----
const registerForm = ref({
  username: "",
  password: "",
  phone: "",
  email: "",
  emailCode: "",
});

/** 是否正在注册提交中 */
const loading = ref(false);

/** 获取验证码按钮倒计时 */
const countdown = ref(0);
const countdownTimer = ref<ReturnType<typeof setInterval> | null>(null);

/**
 * 表单校验
 */
function validateForm(): boolean {
  if (!registerForm.value.username.trim()) {
    ElMessage.warning("请输入账号");
    return false;
  }
  if (!registerForm.value.password.trim()) {
    ElMessage.warning("请输入密码");
    return false;
  }
  if (registerForm.value.password.length < 6) {
    ElMessage.warning("密码长度不能少于6位");
    return false;
  }
  if (!registerForm.value.phone.trim()) {
    ElMessage.warning("请输入手机号");
    return false;
  }
  if (!/^1[3-9]\d{9}$/.test(registerForm.value.phone)) {
    ElMessage.warning("手机号格式不正确");
    return false;
  }
  if (!registerForm.value.email.trim()) {
    ElMessage.warning("请输入邮箱");
    return false;
  }
  if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(registerForm.value.email)) {
    ElMessage.warning("邮箱格式不正确");
    return false;
  }
  if (!registerForm.value.emailCode.trim()) {
    ElMessage.warning("请输入邮箱验证码");
    return false;
  }
  return true;
}

/**
 * 获取邮箱验证码
 */
async function handleSendEmailCode() {
  if (!registerForm.value.email.trim()) {
    ElMessage.warning("请先输入邮箱地址");
    return;
  }
  if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(registerForm.value.email)) {
    ElMessage.warning("邮箱格式不正确");
    return;
  }

  try {
    await sendEmailCode({ email: registerForm.value.email });
    ElMessage.success("验证码已发送，请查收邮件");

    // 开始60秒倒计时
    countdown.value = 60;
    countdownTimer.value = setInterval(() => {
      countdown.value--;
      if (countdown.value <= 0) {
        if (countdownTimer.value) {
          clearInterval(countdownTimer.value);
          countdownTimer.value = null;
        }
      }
    }, 1000);
  } catch {
    // 错误已在响应拦截中处理
  }
}

/**
 * 提交注册
 */
async function handleRegister() {
  if (!validateForm()) return;

  loading.value = true;
  try {
    await register({
      username: registerForm.value.username,
      password: registerForm.value.password,
      phone: registerForm.value.phone,
      email: registerForm.value.email,
      emailCode: registerForm.value.emailCode,
    });

    ElMessage.success("注册成功！请登录");
    router.push("/login");
  } catch {
    // 错误已在响应拦截中处理
  } finally {
    loading.value = false;
  }
}
</script>

<template>
  <div class="register-container">
    <div class="register-card">
      <!-- Logo 区域 -->
      <div class="logo-area">
        <div class="logo-icon">
          <svg width="48" height="48" viewBox="0 0 56 56" fill="none">
            <circle cx="28" cy="28" r="26" fill="var(--mb-secondary)" opacity="0.15" />
            <circle cx="28" cy="28" r="18" fill="var(--mb-primary)" opacity="0.2" />
            <path d="M28 12 L28 20 M28 36 L28 44 M16 28 L24 28 M32 28 L40 28" stroke="var(--mb-secondary)" stroke-width="2.5" stroke-linecap="round" opacity="0.5" />
            <circle cx="28" cy="28" r="6" fill="var(--mb-secondary)" />
            <circle cx="28" cy="28" r="3" fill="white" />
          </svg>
        </div>
        <h1 class="logo-title">MindBridge</h1>
        <p class="logo-subtitle">创建你的账号</p>
      </div>

      <!-- 表单 -->
      <el-form
        :model="registerForm"
        label-position="top"
        class="register-form"
        @keyup.enter="handleRegister"
      >
        <el-form-item label="账号">
          <el-input
            v-model="registerForm.username"
            placeholder="请输入账号"
            :prefix-icon="User"
            clearable
            size="large"
          />
        </el-form-item>

        <el-form-item label="密码">
          <el-input
            v-model="registerForm.password"
            type="password"
            placeholder="至少6位密码"
            :prefix-icon="Lock"
            show-password
            clearable
            size="large"
          />
        </el-form-item>

        <el-form-item label="手机号">
          <el-input
            v-model="registerForm.phone"
            placeholder="请输入手机号"
            :prefix-icon="Iphone"
            maxlength="11"
            clearable
            size="large"
          />
        </el-form-item>

        <el-form-item label="邮箱">
          <el-input
            v-model="registerForm.email"
            placeholder="请输入邮箱地址"
            :prefix-icon="Message"
            clearable
            size="large"
          />
        </el-form-item>

        <el-form-item label="邮箱验证码">
          <div class="code-row">
            <el-input
              v-model="registerForm.emailCode"
              placeholder="请输入验证码"
              maxlength="6"
              size="large"
              class="code-input"
            />
            <el-button
              size="large"
              class="code-btn"
              :disabled="countdown > 0"
              @click="handleSendEmailCode"
            >
              {{ countdown > 0 ? `${countdown}s 后重发` : "获取验证码" }}
            </el-button>
          </div>
        </el-form-item>

        <el-form-item>
          <el-button
            type="primary"
            size="large"
            class="register-btn"
            :loading="loading"
            @click="handleRegister"
          >
            注 册
          </el-button>
        </el-form-item>
      </el-form>

      <!-- 登录链接 -->
      <div class="login-link">
        已有账号？
        <router-link to="/login">返回登录</router-link>
      </div>
    </div>
  </div>
</template>

<style scoped>
.register-container {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #f0f4ff 0%, #e8f8ee 50%, #f5f0ff 100%);
  padding: 20px;
}

.register-card {
  width: 440px;
  max-width: 100%;
  background: rgba(255, 255, 255, 0.95);
  backdrop-filter: blur(10px);
  border-radius: var(--mb-radius-lg);
  padding: 36px 36px 28px;
  box-shadow:
    0 8px 32px rgba(108, 155, 207, 0.12),
    0 2px 8px rgba(0, 0, 0, 0.04);
  transition: box-shadow 0.3s ease;
}

.register-card:hover {
  box-shadow:
    0 12px 40px rgba(108, 155, 207, 0.18),
    0 4px 12px rgba(0, 0, 0, 0.06);
}

.logo-area {
  text-align: center;
  margin-bottom: 20px;
}

.logo-icon {
  margin-bottom: 8px;
}

.logo-title {
  font-size: 24px;
  font-weight: 700;
  color: var(--mb-primary-dark);
  letter-spacing: 2px;
  margin-bottom: 2px;
}

.logo-subtitle {
  font-size: 13px;
  color: #8ab4d4;
  letter-spacing: 2px;
}

.register-form {
  margin-bottom: 4px;
}

:deep(.el-form-item__label) {
  font-size: 13px;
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
  box-shadow: 0 0 0 2px var(--mb-primary) inset;
}

.code-row {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
}

.code-input {
  flex: 1;
}

.code-btn {
  flex-shrink: 0;
  border-radius: 8px;
  background: linear-gradient(135deg, var(--mb-secondary) 0%, var(--mb-primary) 100%);
  color: white;
  border: none;
  font-size: 13px;
  padding: 0 16px;
  height: 40px;
  transition: opacity 0.2s;
}

.code-btn:hover {
  opacity: 0.9;
  color: white;
}

.code-btn:disabled {
  opacity: 0.6;
  color: rgba(255, 255, 255, 0.8);
  background: #c0c8d4;
  border: none;
}

.register-btn {
  width: 100%;
  border-radius: 8px;
  font-size: 16px;
  letter-spacing: 4px;
  height: 44px;
  background: linear-gradient(135deg, var(--mb-primary) 0%, var(--mb-secondary) 100%);
  border: none;
  transition: opacity 0.2s, transform 0.1s;
}

.register-btn:hover {
  opacity: 0.92;
  transform: translateY(-1px);
}

.register-btn:active {
  transform: translateY(0);
}

.login-link {
  text-align: center;
  font-size: 14px;
  color: #888;
}

.login-link a {
  color: var(--mb-primary);
  text-decoration: none;
  font-weight: 500;
  margin-left: 2px;
}

.login-link a:hover {
  color: var(--mb-primary-dark);
  text-decoration: underline;
}
</style>
