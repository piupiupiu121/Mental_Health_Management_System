<script setup lang="ts">
import { ref, computed, onMounted } from "vue";
import { ElMessage, ElMessageBox } from "element-plus";
import { useUserStore } from "@/stores/user";
import { useRouter } from "vue-router";
import * as userApi from "@/api/user";

const userStore = useUserStore();
const router = useRouter();

const profile = ref<userApi.UserProfile | null>(null);
const stats = ref<userApi.UserStats | null>(null);
const avatarUploading = ref(false);

const editingNickname = ref(false);
const editingEmail = ref(false);
const nicknameInput = ref("");
const emailInput = ref("");

const anonymousMode = ref(false);
const showPasswordDialog = ref(false);
const passwordLoading = ref(false);
const passwordFormRef = ref();
const passwordForm = ref({ oldPassword: "", newPassword: "", confirmPassword: "" });
const passwordRules = {
  oldPassword: [{ required: true, message: "请输入旧密码", trigger: "blur" }],
  newPassword: [{ required: true, message: "请输入新密码", trigger: "blur" }, { min: 6, message: "密码至少6位", trigger: "blur" }],
  confirmPassword: [{ required: true, message: "请再次输入新密码", trigger: "blur" }, { validator: (_r, v, cb) => v === passwordForm.value.newPassword ? cb() : cb(new Error("两次输入的密码不一致")), trigger: "blur" }],
};

const userInitial = computed(() => {
  const name = profile.value?.nickname || profile.value?.username || userStore.username || "U";
  return name.charAt(0).toUpperCase();
});

const displayName = computed(() => profile.value?.nickname || profile.value?.username || "用户");

const displayPhone = computed(() => {
  const p = profile.value?.phone;
  return p && p.length >= 7 ? p.substring(0,3) + "****" + p.substring(p.length-4) : "未绑定手机";
});

const avatarUrl = computed(() => {
  return profile.value?.avatar || "";
});

function formatDate(dateStr: string | undefined): string {
  if (!dateStr) return "未知";
  try { return new Date(dateStr).toLocaleDateString("zh-CN", { year: "numeric", month: "long", day: "numeric" }); }
  catch { return dateStr; }
}

function formatTime(dateStr: string | undefined): string {
  if (!dateStr) return "未知";
  try { return new Date(dateStr).toLocaleString("zh-CN"); }
  catch { return dateStr; }
}

async function loadProfile() {
  try {
    const res = await userApi.getProfile();
    if (res.code === 200 && res.data) {
      profile.value = res.data;
      anonymousMode.value = res.data.anonymousMode || false;
      nicknameInput.value = res.data.nickname || "";
      emailInput.value = res.data.email || "";
    }
  } catch {}
}

async function loadStats() {
  try {
    const res = await userApi.getUserStats();
    if (res.code === 200 && res.data) stats.value = res.data;
  } catch {}
}

function startEditNickname() {
  nicknameInput.value = profile.value?.nickname || "";
  editingNickname.value = true;
}

async function saveNickname() {
  if (!nicknameInput.value.trim()) {
    ElMessage.warning("昵称不能为空");
    return;
  }
  editingNickname.value = false;
  if (nicknameInput.value === profile.value?.nickname) return;
  try {
    await userApi.updateProfile({ nickname: nicknameInput.value.trim(), email: profile.value?.email || "" });
    if (profile.value) profile.value.nickname = nicknameInput.value.trim();
    ElMessage.success("昵称已更新");
  } catch { editingNickname.value = true; }
}

function startEditEmail() {
  emailInput.value = profile.value?.email || "";
  editingEmail.value = true;
}

async function saveEmail() {
  if (!emailInput.value.trim()) { ElMessage.warning("邮箱不能为空"); return; }
  if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(emailInput.value.trim())) { ElMessage.warning("邮箱格式不正确"); return; }
  editingEmail.value = false;
  if (emailInput.value.trim() === profile.value?.email) return;
  try {
    await userApi.updateProfile({ nickname: profile.value?.nickname || "", email: emailInput.value.trim() });
    if (profile.value) profile.value.email = emailInput.value.trim();
    ElMessage.success("邮箱已更新");
  } catch { editingEmail.value = true; }
}

async function uploadAvatar(file: File) {
  avatarUploading.value = true;
  try {
    const res = await userApi.uploadAvatar(file);
    if (res.code === 200 && res.data) {
      if (profile.value) profile.value.avatar = res.data as string;
      ElMessage.success("头像已更新");
    }
  } catch {}
  finally { avatarUploading.value = false; }
}

async function handleAvatarChange(file: File) {
  const isValidType = ["image/jpeg", "image/png", "image/gif", "image/webp"].includes(file.type);
  if (!isValidType) { ElMessage.warning("只支持 JPG/PNG/GIF/WebP 格式"); return false; }
  const isLt2M = file.size / 1024 / 1024 < 2;
  if (!isLt2M) { ElMessage.warning("头像大小不能超过 2MB"); return false; }
  await uploadAvatar(file);
  return false;
}

async function handleChangePassword() {
  if (!passwordFormRef.value) return;
  try { await passwordFormRef.value.validate(); } catch { return; }
  passwordLoading.value = true;
  try {
    await userApi.changePassword({ oldPassword: passwordForm.value.oldPassword, newPassword: passwordForm.value.newPassword });
    ElMessage.success("密码修改成功");
    showPasswordDialog.value = false;
    passwordForm.value = { oldPassword: "", newPassword: "", confirmPassword: "" };
    passwordFormRef.value?.resetFields();
  } catch {}
  finally { passwordLoading.value = false; }
}

async function handleAnonymousChange(val: boolean) {
  try {
    await userApi.updateProfile({ nickname: profile.value?.nickname || "", email: profile.value?.email || "" });
    ElMessage.success(val ? "已开启匿名模式" : "已关闭匿名模式");
  } catch { anonymousMode.value = !val; }
}

async function handleExportData() {
  try {
    const res = await userApi.exportUserData();
    if (res.code === 200 && res.data) {
      const blob = new Blob([JSON.stringify(res.data, null, 2)], { type: "application/json" });
      const url = URL.createObjectURL(blob);
      const a = document.createElement("a");
      a.href = url;
      a.download = "mindbridge_export_" + new Date().toISOString().slice(0,10) + ".json";
      a.click();
      URL.revokeObjectURL(url);
      ElMessage.success("数据导出成功");
    }
  } catch {}
}

async function handleDeactivate() {
  try {
    await ElMessageBox.confirm("确定要注销账号吗？注销后所有数据将被删除且不可恢复。", "注销确认", { confirmButtonText: "确定注销", cancelButtonText: "取消", type: "warning" });
  } catch { return; }
  try {
    await userApi.deactivateAccount();
    ElMessage.success("账号已注销");
    userStore.clearUserInfo();
    router.push("/login");
  } catch {}
}

onMounted(() => { loadProfile(); loadStats(); });
</script>

<template>
  <div class="profile-page">
    <div class="page-header">
      <h1 class="page-title">个人中心</h1>
      <p class="page-desc">管理您的账户信息与隐私设置</p>
    </div>

    <div class="profile-card">
      <div class="profile-bg"></div>
      <div class="profile-info">
        <!-- Avatar -->
        <div class="avatar-wrapper">
          <el-upload :show-file-list="false" :before-upload="handleAvatarChange" accept="image/jpeg,image/png,image/gif,image/webp">
            <div class="avatar-circle">
              <img v-if="avatarUrl" :src="avatarUrl" class="avatar-img" />
              <span v-else class="avatar-text">{{ userInitial }}</span>
              <div class="avatar-overlay">
                <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="white" stroke-width="2"><path d="M23 19a2 2 0 0 1-2 2H3a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h4l2-3h6l2 3h4a2 2 0 0 1 2 2z"/><circle cx="12" cy="13" r="4"/></svg>
                <span>更换头像</span>
              </div>
              <div v-if="avatarUploading" class="avatar-loading"><div class="spinner"/></div>
            </div>
          </el-upload>
        </div>

        <!-- Info fields -->
        <div class="info-detail">
          <!-- Nickname -->
          <div class="info-field">
            <template v-if="editingNickname">
              <el-input v-model="nicknameInput" size="small" class="inline-input" maxlength="20" @keyup.enter="saveNickname" @blur="saveNickname" />
            </template>
            <template v-else>
              <h2 class="info-nickname" @click="startEditNickname">{{ displayName }}</h2>
              <el-icon class="edit-btn" @click="startEditNickname"><svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4L18.5 2.5z"/></svg></el-icon>
            </template>
          </div>

          <!-- Email -->
          <div class="info-field">
            <span class="field-label">邮箱：</span>
            <template v-if="editingEmail">
              <el-input v-model="emailInput" size="small" class="inline-input" @keyup.enter="saveEmail" @blur="saveEmail" />
            </template>
            <template v-else>
              <span class="field-value" @click="startEditEmail">{{ profile?.email || "未设置" }}</span>
              <el-icon class="edit-btn" @click="startEditEmail"><svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4L18.5 2.5z"/></svg></el-icon>
            </template>
          </div>

          <!-- Phone -->
          <div class="info-field"><span class="field-label">手机：</span><span class="field-value">{{ displayPhone }}</span></div>

          <!-- Login info -->
          <div class="info-meta">
            <span>注册时间：{{ formatDate(profile?.createTime) }}</span>
            <el-divider direction="vertical" />
            <span>上次登录：{{ formatTime(profile?.lastLoginTime) }}</span>
          </div>
        </div>
      </div>
    </div>

    <!-- Stats -->
    <div class="stats-row">
      <div class="stat-card" style="border-left: 4px solid #2f6b62">
        <div class="stat-icon" style="background: rgba(47, 107, 98,0.10); color: #2f6b62">
          <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/></svg>
        </div>
        <div class="stat-body"><span class="stat-value">{{ stats?.chatCount ?? 0 }}</span><span class="stat-label">累计对话</span></div>
      </div>
      <div class="stat-card" style="border-left: 4px solid #4f7f65">
        <div class="stat-icon" style="background: rgba(79, 127, 101,0.10); color: #4f7f65">
          <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 20h9"/><path d="M16.5 3.5a2.121 2.121 0 0 1 3 3L7 19l-4 1 1-4L16.5 3.5z"/></svg>
        </div>
        <div class="stat-body"><span class="stat-value">{{ stats?.checkinDays ?? 0 }}</span><span class="stat-label">累计打卡</span></div>
      </div>
      <div class="stat-card" style="border-left: 4px solid #c67a52">
        <div class="stat-icon" style="background: rgba(198, 122, 82,0.10); color: #c67a52">
          <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 12l2 2 4-4"/><path d="M12 2a10 10 0 1 0 0 20 10 10 0 0 0 0-20z"/></svg>
        </div>
        <div class="stat-body"><span class="stat-value">{{ stats?.assessmentCount ?? 0 }}</span><span class="stat-label">累计测评</span></div>
      </div>
    </div>

    <!-- Functions -->
    <div class="function-section">
      <h3 class="section-title">账户设置</h3>
      <div class="function-list">
        <div class="function-item" @click="showPasswordDialog = true">
          <div class="func-left">
            <div class="func-icon" style="background: rgba(47, 107, 98,0.10); color: #2f6b62">
              <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="11" width="18" height="11" rx="2" ry="2"/><path d="M7 11V7a5 5 0 0 1 10 0v4"/></svg>
            </div>
            <div class="func-text"><span class="func-label">修改密码</span><span class="func-desc">定期更换密码以保障账户安全</span></div>
          </div>
          <el-icon color="#8a9691"><svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="9 18 15 12 9 6"/></svg></el-icon>
        </div>
        <div class="function-item">
          <div class="func-left">
            <div class="func-icon" style="background: rgba(79, 127, 101,0.10); color: #4f7f65">
              <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17.94 17.94A10.07 10.07 0 0 1 12 20c-7 0-11-8-11-8a18.45 18.45 0 0 1 5.06-5.94M9.9 4.24A9.12 9.12 0 0 1 12 4c7 0 11 8 11 8a18.5 18.5 0 0 1-2.16 3.19m-6.72-1.07a3 3 0 1 1-4.24-4.24"/><line x1="1" y1="1" x2="23" y2="23"/></svg>
            </div>
            <div class="func-text"><span class="func-label">匿名模式</span><span class="func-desc">开启后您的个人信息将被隐藏</span></div>
          </div>
          <el-switch v-model="anonymousMode" @change="handleAnonymousChange" />
        </div>
        <div class="function-item" @click="handleExportData">
          <div class="func-left">
            <div class="func-icon" style="background: rgba(198, 122, 82,0.10); color: #c67a52">
              <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
            </div>
            <div class="func-text"><span class="func-label">导出我的数据</span><span class="func-desc">下载您的所有对话记录与测评数据</span></div>
          </div>
          <el-icon color="#8a9691"><svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="9 18 15 12 9 6"/></svg></el-icon>
        </div>
        <div class="function-item danger-item" @click="handleDeactivate">
          <div class="func-left">
            <div class="func-icon" style="background: rgba(181, 68, 62,0.10); color: #b5443e">
              <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4"/><polyline points="16 17 21 12 16 7"/><line x1="21" y1="12" x2="9" y2="12"/></svg>
            </div>
            <div class="func-text"><span class="func-label func-danger">注销账号</span><span class="func-desc">注销后所有数据将被删除且不可恢复</span></div>
          </div>
          <el-icon color="#8a9691"><svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="9 18 15 12 9 6"/></svg></el-icon>
        </div>
      </div>
    </div>

    <div class="footer-info">
      <div class="hotline"><span class="hotline-icon">&#9742;</span><span>心理援助热线：12355（24小时）</span></div>
      <div class="version">MindBridge v1.0 &copy; 2024</div>
    </div>

    <el-dialog v-model="showPasswordDialog" title="修改密码" width="400px" :close-on-click-modal="false">
      <el-form ref="passwordFormRef" :model="passwordForm" :rules="passwordRules" label-width="0">
        <el-form-item prop="oldPassword"><el-input v-model="passwordForm.oldPassword" type="password" placeholder="请输入旧密码" show-password /></el-form-item>
        <el-form-item prop="newPassword"><el-input v-model="passwordForm.newPassword" type="password" placeholder="请输入新密码（至少6位）" show-password /></el-form-item>
        <el-form-item prop="confirmPassword"><el-input v-model="passwordForm.confirmPassword" type="password" placeholder="请再次输入新密码" show-password /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showPasswordDialog = false">取消</el-button>
        <el-button type="primary" :loading="passwordLoading" @click="handleChangePassword">确认修改</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.profile-page { max-width: 820px; margin: 0 auto; padding-bottom: 40px; }
.page-header { margin-bottom: 20px; }
.page-title { font-size: 26px; font-weight: 700; color: var(--mb-text); margin: 0 0 6px; }
.page-desc { font-size: 15px; color: var(--mb-text-muted); margin: 0; }

.profile-card { position: relative; background: #fff; border-radius: var(--mb-radius-lg); overflow: hidden; box-shadow: 0 2px 12px rgba(47, 107, 98,0.08); margin-bottom: 20px; }
.profile-bg { height: 100px; background: var(--mb-primary); }
.profile-info { display: flex; align-items: flex-start; gap: 24px; padding: 0 24px 24px; margin-top: -40px; }

.avatar-wrapper { flex-shrink: 0; position: relative; }
.avatar-circle { width: 80px; height: 80px; border-radius: 50%; background: var(--mb-primary); display: flex; align-items: center; justify-content: center; border: 4px solid #fff; box-shadow: 0 2px 8px rgba(0,0,0,0.08); cursor: pointer; position: relative; overflow: hidden; }
.avatar-img { width: 100%; height: 100%; object-fit: cover; }
.avatar-text { font-size: 28px; font-weight: 700; color: #fff; }
.avatar-overlay { position: absolute; inset: 0; background: rgba(0,0,0,0.5); display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 2px; color: #fff; font-size: 13px; opacity: 0; transition: opacity 0.2s; }
.avatar-circle:hover .avatar-overlay { opacity: 1; }
.avatar-loading { position: absolute; inset: 0; display: flex; align-items: center; justify-content: center; background: rgba(255,255,255,0.7); border-radius: 50%; }
.spinner { width: 24px; height: 24px; border: 2px solid var(--mb-primary); border-top-color: transparent; border-radius: 50%; animation: spin 0.6s linear infinite; }
@keyframes spin { to { transform: rotate(360deg); } }

.info-detail { flex: 1; padding-top: 20px; }
.info-field { display: flex; align-items: center; gap: 6px; margin-bottom: 6px; }
.info-nickname { font-size: 22px; font-weight: 700; color: var(--mb-text); margin: 0; cursor: pointer; display: inline; }
.inline-input { width: 200px; }
.edit-btn { cursor: pointer; color: #8a9691; flex-shrink: 0; }
.edit-btn:hover { color: var(--mb-primary); }
.field-label { font-size: 14px; color: var(--mb-text-muted); white-space: nowrap; }
.field-value { font-size: 14px; color: var(--mb-text); cursor: pointer; }
.field-value:hover { color: var(--mb-primary); }
.info-meta { font-size: 14px; color: var(--mb-text-muted); margin-top: 4px; display: flex; align-items: center; gap: 6px; flex-wrap: wrap; }

.stats-row { display: grid; grid-template-columns: repeat(3, 1fr); gap: 14px; margin-bottom: 20px; }
.stat-card { display: flex; align-items: center; gap: 14px; background: #fff; border-radius: var(--mb-radius-lg); padding: 18px 16px; box-shadow: 0 2px 8px rgba(47, 107, 98,0.06); }
.stat-icon { width: 44px; height: 44px; display: flex; align-items: center; justify-content: center; border-radius: 12px; flex-shrink: 0; }
.stat-body { display: flex; flex-direction: column; }
.stat-value { font-size: 24px; font-weight: 700; color: var(--mb-text); line-height: 1.2; }
.stat-label { font-size: 13px; color: var(--mb-text-muted); margin-top: 2px; }

.function-section { margin-bottom: 20px; }
.section-title { font-size: 16px; font-weight: 600; color: var(--mb-text); margin: 0 0 12px; }
.function-list { background: #fff; border-radius: var(--mb-radius-lg); overflow: hidden; box-shadow: 0 2px 8px rgba(47, 107, 98,0.06); }
.function-item { display: flex; align-items: center; justify-content: space-between; padding: 16px 20px; cursor: pointer; transition: background 0.2s; border-bottom: 1px solid var(--mb-bg); }
.function-item:last-child { border-bottom: none; }
.function-item:hover { background: #f7f4ed; }
.func-left { display: flex; align-items: center; gap: 14px; }
.func-icon { width: 40px; height: 40px; display: flex; align-items: center; justify-content: center; border-radius: 10px; flex-shrink: 0; }
.func-text { display: flex; flex-direction: column; gap: 2px; }
.func-label { font-size: 15px; font-weight: 600; color: var(--mb-text); }
.func-desc { font-size: 13px; color: var(--mb-text-muted); }
.func-danger { color: #b5443e; }
.danger-item:hover { background: #fbf2ed; }

.footer-info { text-align: center; padding: 20px 0; color: #8a9691; font-size: 14px; }
.hotline { margin-bottom: 8px; display: flex; align-items: center; justify-content: center; gap: 6px; }
.hotline-icon { font-size: 16px; }
.version { color: #b8c2bd; }

@media (max-width: 768px) {
  .stats-row { grid-template-columns: repeat(2, 1fr); }
  .profile-info { flex-direction: column; align-items: center; text-align: center; margin-top: -50px; }
  .info-detail { padding-top: 0; display: flex; flex-direction: column; align-items: center; }
  .info-meta { justify-content: center; }
  .page-title { font-size: 22px; }
}
@media (max-width: 400px) {
  .stats-row { grid-template-columns: 1fr 1fr; gap: 10px; }
  .stat-card { padding: 12px 10px; }
  .stat-value { font-size: 20px; }
}

/* Final visual pass */
.profile-page { max-width: 980px; }
.page-header { padding-bottom: 18px; border-bottom: 1px solid var(--mb-border); }
.page-title { font-size: 24px; font-weight: 650; letter-spacing: -0.3px; }
.profile-card { border: 1px solid var(--mb-border); background: var(--mb-card); box-shadow: none; }
.profile-bg { height: 78px; background: var(--mb-primary); }
.profile-info { margin-top: -34px; }
.avatar-circle { width: 72px; height: 72px; border: 3px solid var(--mb-card); box-shadow: none; }
.avatar-text { font-size: 25px; font-weight: 600; }
.info-nickname { font-size: 20px; font-weight: 650; }
.stats-row { gap: 12px; }
.stat-card { padding: 16px 14px; border: 1px solid var(--mb-border); border-radius: 10px; background: var(--mb-card); box-shadow: none; }
.stat-icon { width: 36px; height: 36px; border-radius: 8px; }
.stat-value { font-size: 22px; font-weight: 650; }
.function-list { border: 1px solid var(--mb-border); border-radius: 10px; background: var(--mb-card); box-shadow: none; }
.function-item { border-bottom-color: var(--mb-border); }
.function-item:hover { background: var(--mb-surface-muted); }
.func-icon { width: 36px; height: 36px; border-radius: 8px; }
.func-label { font-size: 14px; font-weight: 600; }
.footer-info { color: var(--mb-text-muted); }
.version { color: var(--mb-text-muted); }
@media (max-width: 768px) { .profile-info { margin-top: -40px; } }
</style>
