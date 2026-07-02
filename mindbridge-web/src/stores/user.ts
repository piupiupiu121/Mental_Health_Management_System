import { defineStore } from "pinia";
import { ref } from "vue";
import { ElMessage } from "element-plus";
import router from "@/router";

/**
 * 用户状态管理
 * 存储登录用户信息和 Token
 */
export const useUserStore = defineStore(
  "user",
  () => {
    /** JWT Token */
    const token = ref<string>("");
    /** 用户名 */
    const username = ref<string>("");
    /** 用户角色 */
    const role = ref<string>("");
    /** 用户头像 URL（空字符串时使用默认图标） */
    const avatar = ref<string>("");

    /**
     * 保存登录信息
     */
    function setUserInfo(
      newToken: string,
      newUsername: string,
      newRole: string,
      newAvatar?: string
    ) {
      token.value = newToken;
      username.value = newUsername;
      role.value = newRole;
      avatar.value = newAvatar || "";
      localStorage.setItem("token", newToken);
      localStorage.setItem("username", newUsername);
      localStorage.setItem("role", newRole);
      if (newAvatar) {
        localStorage.setItem("avatar", newAvatar);
      }
    }

    /**
     * 清除登录信息（退出登录）
     */
    function clearUserInfo() {
      token.value = "";
      username.value = "";
      role.value = "";
      avatar.value = "";
      localStorage.removeItem("token");
      localStorage.removeItem("username");
      localStorage.removeItem("role");
      localStorage.removeItem("avatar");
    }

    /**
     * 退出登录——清空状态并跳转登录页
     */
    function logout() {
      clearUserInfo();
      ElMessage.success("已退出登录");
      router.push("/login");
    }

    /**
     * 从 localStorage 恢复登录状态
     */
    function restoreFromLocal() {
      const savedToken = localStorage.getItem("token");
      if (savedToken) {
        token.value = savedToken;
      }
      const savedUsername = localStorage.getItem("username");
      if (savedUsername) {
        username.value = savedUsername;
      }
      const savedRole = localStorage.getItem("role");
      if (savedRole) {
        role.value = savedRole;
      }
      const savedAvatar = localStorage.getItem("avatar");
      if (savedAvatar) {
        avatar.value = savedAvatar;
      }
    }

    return {
      token,
      username,
      role,
      avatar,
      setUserInfo,
      clearUserInfo,
      restoreFromLocal,
      logout,
    };
  },
  {
    persist: false, // 不使用持久化插件，手动管理 localStorage
  }
);