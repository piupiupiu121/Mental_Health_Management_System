<script setup lang="ts">
import { ref } from "vue";
import { useRouter } from "vue-router";
import { ElMessage } from "element-plus";
import { User, Lock, Iphone, Message } from "@element-plus/icons-vue";
import { register, sendEmailCode } from "@/api/user";
import AppBrand from "@/components/common/AppBrand.vue";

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
  <div class="mb-auth-shell">
    <aside class="mb-auth-brand">
      <AppBrand subtitle="心理支持系统" />

      <div class="mb-auth-copy">
        <p class="mb-auth-kicker">从一次记录开始</p>
        <h1 class="mb-auth-title">先照顾好自己，再慢慢处理其他事情。</h1>
        <p class="mb-auth-desc">
          创建账号后，你可以记录情绪、完成心理测评，并在需要时与 AI 或疏导师沟通。
        </p>
        <div class="mb-auth-points">
          <div class="mb-auth-point"><span>01</span>一个账号进入完整心理支持流程</div>
          <div class="mb-auth-point"><span>02</span>只收集完成服务所必需的信息</div>
          <div class="mb-auth-point"><span>03</span>随时可以停止记录或退出登录</div>
        </div>
      </div>

      <p class="mb-auth-brand-footer">
        你的感受很重要。<br />
        如果正处于紧急危险中，请优先联系当地急救服务。
      </p>
    </aside>

    <main class="mb-auth-form-panel">
      <div class="mb-auth-form-wrap register-wrap">
        <AppBrand class="mb-auth-mobile-brand" subtitle="心理支持系统" />

        <div class="mb-auth-form-head">
          <p class="form-kicker">注册</p>
          <h1>创建你的账号</h1>
          <p>填写必要信息，建立私密、稳定的心理支持空间。</p>
        </div>

        <el-form
          :model="registerForm"
          label-position="top"
          class="register-form"
          @keyup.enter="handleRegister"
        >
          <div class="form-grid">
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
                placeholder="至少 6 位密码"
                :prefix-icon="Lock"
                show-password
                clearable
                size="large"
              />
            </el-form-item>
          </div>

          <div class="form-grid">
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
          </div>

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

          <el-form-item class="submit-item">
            <el-button
              type="primary"
              size="large"
              class="mb-auth-submit"
              :loading="loading"
              @click="handleRegister"
            >
              注册
            </el-button>
          </el-form-item>
        </el-form>

        <p class="mb-auth-switch">
          已有账号？
          <router-link to="/login">返回登录</router-link>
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
.register-wrap {
  width: min(100%, 460px);
}

.form-kicker {
  margin: 0 0 8px;
  color: var(--mb-primary);
  font-size: 13px;
  font-weight: 650;
  letter-spacing: 1px;
}

.register-form :deep(.el-form-item) {
  margin-bottom: 18px;
}

.register-form :deep(.el-form-item__label) {
  padding-bottom: 7px;
  font-size: 14px;
}

.register-form :deep(.el-input__wrapper) {
  min-height: 44px;
}

.form-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px;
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
  min-width: 112px;
  height: 44px;
  flex: 0 0 auto;
  color: var(--mb-primary);
  border-color: var(--mb-border-strong);
  background: var(--mb-card);
}

.code-btn:hover:not(:disabled) {
  color: var(--mb-primary-dark);
  border-color: var(--mb-primary);
  background: var(--mb-primary-soft);
}

.submit-item {
  margin-top: 6px;
  margin-bottom: 0 !important;
}

.submit-item :deep(.el-form-item__content) {
  display: block;
}

@media (max-width: 520px) {
  .form-grid {
    grid-template-columns: 1fr;
    gap: 0;
  }

  .code-btn {
    min-width: 100px;
    padding: 0 10px;
    font-size: 13px;
  }
}
</style>