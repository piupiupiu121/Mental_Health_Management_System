<script setup lang="ts">
import CommunicationChat from "./CommunicationChat.vue";

const visible = defineModel<boolean>({ default: false });

const props = withDefaults(
  defineProps<{
    alertId?: number;
    peerName?: string;
    role?: "counselor" | "user";
    canSend?: boolean;
  }>(),
  { alertId: undefined, peerName: "", role: "counselor", canSend: true }
);
</script>

<template>
  <el-drawer v-model="visible" title="在线沟通" size="520px" destroy-on-close>
    <div class="drawer-body">
      <CommunicationChat
        v-if="visible && alertId"
        :key="alertId"
        :alert-id="alertId"
        :peer-name="peerName || ''"
        :role="role || 'counselor'"
        :can-send="canSend"
      />
    </div>
  </el-drawer>
</template>

<style scoped>
.drawer-body {
  height: 100%;
}
</style>
