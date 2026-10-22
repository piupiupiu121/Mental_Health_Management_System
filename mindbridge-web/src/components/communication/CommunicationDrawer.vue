<script setup lang="ts">
import CommunicationChat from "./CommunicationChat.vue";

const visible = defineModel<boolean>({ default: false });

withDefaults(
  defineProps<{
    alertId?: number;
    appointmentId?: number;
    peerName?: string;
    role?: "counselor" | "user";
    canSend?: boolean;
  }>(),
  { alertId: undefined, appointmentId: undefined, peerName: "", role: "counselor", canSend: true }
);
</script>

<template>
  <el-drawer v-model="visible" :title="appointmentId ? '预约沟通' : '在线沟通'" size="520px" destroy-on-close>
    <div class="drawer-body">
      <CommunicationChat
        v-if="visible && (alertId || appointmentId)"
        :key="appointmentId || alertId"
        :alert-id="alertId"
        :appointment-id="appointmentId"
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
