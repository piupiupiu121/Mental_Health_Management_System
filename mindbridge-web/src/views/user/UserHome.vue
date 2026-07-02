<script setup lang="ts">
import { useUserStore } from "@/stores/user";

const userStore = useUserStore();
</script>

<template>
  <div class="user-home">
    <div class="welcome-card">
      <h1 class="welcome-title">
        欢迎回来，<span class="welcome-name">{{ userStore.username || "用户" }}</span>
      </h1>
      <p class="welcome-desc">今天感觉怎么样？让 MindBridge 陪伴你的每一次倾诉。</p>
    </div>
  </div>
</template>

<style scoped>
.user-home {
  max-width: 800px;
  margin: 0 auto;
}

.welcome-card {
  background: linear-gradient(135deg, rgba(108, 155, 207, 0.06), rgba(125, 206, 160, 0.06));
  border-radius: 16px;
  padding: 48px 40px;
  text-align: center;
}

.welcome-title {
  font-size: 28px;
  font-weight: 700;
  color: #2c3e50;
  margin: 0 0 12px;
}

.welcome-name {
  background: linear-gradient(135deg, #6c9bcf, #7dcea0);
  -webkit-background-clip: text;
  background-clip: text;
  -webkit-text-fill-color: transparent;
}

.welcome-desc {
  font-size: 16px;
  color: #7a8a9a;
  margin: 0;
}
</style>