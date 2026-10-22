<script setup lang="ts">
import { computed, nextTick, onMounted, onUnmounted, ref } from "vue";
import { ElMessage } from "element-plus";
import { CloseBold, Phone, VideoCamera } from "@element-plus/icons-vue";
import type { Client, IFrame, StompSubscription } from "@stomp/stompjs";
import { createStompClient } from "@/utils/stomp";
import { getIceServers } from "@/utils/webrtc";
import { onAppointmentCallRequest, type AppointmentCallStartDetail } from "@/utils/appointmentCall";

type CallMode = AppointmentCallStartDetail["mode"];
type CallState = "idle" | "calling" | "incoming" | "connecting" | "active";

type StartCallOptions = AppointmentCallStartDetail;

interface CallSignal {
  appointmentId: number;
  type: "invite" | "accept" | "offer" | "answer" | "ice" | "reject" | "busy" | "end";
  fromUserId: number;
  fromRole: "user" | "counselor";
  fromName: string;
  consultationType: CallMode;
  topic?: string;
  payload: Record<string, unknown>;
}

defineProps<{ role: "user" | "counselor" }>();

const callState = ref<CallState>("idle");
const callInfo = ref<StartCallOptions | null>(null);
const connected = ref(false);
const connectionError = ref("");
const micEnabled = ref(true);
const cameraEnabled = ref(true);
const callSeconds = ref(0);
const localVideo = ref<HTMLVideoElement | null>(null);
const remoteVideo = ref<HTMLVideoElement | null>(null);
const remoteAudio = ref<HTMLAudioElement | null>(null);

let client: Client | null = null;
let subscription: StompSubscription | null = null;
let peerConnection: RTCPeerConnection | null = null;
let localStream: MediaStream | null = null;
let remoteStream: MediaStream | null = null;
let pendingCandidates: RTCIceCandidateInit[] = [];
let responseTimer: ReturnType<typeof setTimeout> | null = null;
let callTimer: ReturnType<typeof setInterval> | null = null;
let removeCallRequestListener: (() => void) | null = null;

const isVideo = computed(() => callInfo.value?.mode === "video");
const callVisible = computed(() => ["calling", "connecting", "active"].includes(callState.value));
const stateLabel = computed(() => {
  if (callState.value === "calling") return "正在呼叫对方…";
  if (callState.value === "connecting") return "正在建立连接…";
  if (callState.value === "active") return `通话中 ${formatDuration(callSeconds.value)}`;
  return "";
});

function formatDuration(seconds: number): string {
  const minute = Math.floor(seconds / 60).toString().padStart(2, "0");
  const second = (seconds % 60).toString().padStart(2, "0");
  return `${minute}:${second}`;
}

function connect() {
  client = createStompClient(
    () => {
      connected.value = true;
      connectionError.value = "";
      subscribeSignals();
    },
    (message) => {
      connected.value = false;
      connectionError.value = message;
    },
    () => {
      connected.value = false;
    },
  );
  client.activate();
}

function wait(ms: number) {
  return new Promise((resolve) => setTimeout(resolve, ms));
}

async function ensureConnection(timeoutMs = 8000): Promise<boolean> {
  if (connected.value) return true;
  if (!client) connect();
  if (client && !client.active) client.activate();
  const deadline = Date.now() + timeoutMs;
  while (Date.now() < deadline) {
    if (connected.value) return true;
    await wait(100);
  }
  return connected.value;
}

function subscribeSignals() {
  if (!client?.connected) return;
  if (subscription) subscription.unsubscribe();
  subscription = client.subscribe("/user/queue/appointment-call", (frame) => handleSignalFrame(frame));
}

function handleSignalFrame(frame: IFrame) {
  try {
    const signal = JSON.parse(frame.body) as CallSignal;
    void handleSignal(signal);
  } catch (error) {
    console.warn("无法解析预约通话信令", error);
  }
}

async function handleSignal(signal: CallSignal) {
  if (signal.type === "invite") {
    if (callState.value !== "idle") {
      sendSignal(signal.appointmentId, "busy");
      return;
    }
    callInfo.value = {
      appointmentId: signal.appointmentId,
      mode: signal.consultationType,
      peerName: signal.fromName,
      topic: signal.topic,
    };
    callState.value = "incoming";
    return;
  }

  if (!callInfo.value || signal.appointmentId !== callInfo.value.appointmentId) return;
  if (signal.type === "accept") {
    if (callState.value === "calling") await createOffer();
    return;
  }
  if (signal.type === "offer") return acceptOffer(signal.payload);
  if (signal.type === "answer") return applyAnswer(signal.payload);
  if (signal.type === "ice") return applyRemoteCandidate(signal.payload);
  if (signal.type === "reject") {
    ElMessage.info("对方暂时无法接听");
    cleanupCall();
    return;
  }
  if (signal.type === "busy") {
    ElMessage.warning("对方正在通话中，请稍后再试");
    cleanupCall();
    return;
  }
  if (signal.type === "end") {
    ElMessage.info("通话已结束");
    cleanupCall();
  }
}

async function startCall(options: StartCallOptions) {
  if (callState.value !== "idle") {
    ElMessage.warning("当前已有通话正在进行");
    return;
  }
  if (!(await ensureConnection())) {
    const detail = connectionError.value ? `：${connectionError.value}` : "";
    ElMessage.error(`实时通信连接失败${detail}。请刷新页面或确认后端 WebSocket 服务正常。`);
    return;
  }
  callInfo.value = { ...options };
  callState.value = "calling";
  micEnabled.value = true;
  cameraEnabled.value = true;
  try {
    await startLocalMedia(options.mode);
    createPeerConnection();
    sendSignal(options.appointmentId, "invite");
    responseTimer = setTimeout(() => {
      if (callState.value === "calling") {
        ElMessage.info("对方暂未接听");
        sendSignal(options.appointmentId, "end");
        cleanupCall();
      }
    }, 30000);
  } catch (error) {
    console.error("无法获取麦克风或摄像头权限", error);
    ElMessage.error("无法访问麦克风或摄像头，请检查浏览器权限");
    sendSignal(options.appointmentId, "end");
    cleanupCall();
  }
}

async function acceptIncoming() {
  if (!callInfo.value || callState.value !== "incoming") return;
  const info = { ...callInfo.value };
  callState.value = "connecting";
  try {
    await startLocalMedia(info.mode);
    createPeerConnection();
    sendSignal(info.appointmentId, "accept");
  } catch (error) {
    console.error("无法获取麦克风或摄像头权限", error);
    ElMessage.error("无法访问麦克风或摄像头，请检查浏览器权限");
    sendSignal(info.appointmentId, "reject");
    cleanupCall();
  }
}

function rejectIncoming() {
  if (callInfo.value) sendSignal(callInfo.value.appointmentId, "reject");
  cleanupCall();
}

async function startLocalMedia(mode: CallMode) {
  localStream = await navigator.mediaDevices.getUserMedia({
    audio: true,
    video: mode === "video" ? { facingMode: "user" } : false,
  });
  if (mode === "video") {
    await nextTick();
    if (localVideo.value) localVideo.value.srcObject = localStream;
  }
}

function createPeerConnection() {
  peerConnection = new RTCPeerConnection({ iceServers: getIceServers() });
  localStream?.getTracks().forEach((track) => peerConnection?.addTrack(track, localStream!));
  peerConnection.onicecandidate = (event) => {
    if (event.candidate && callInfo.value) {
      sendSignal(callInfo.value.appointmentId, "ice", { candidate: event.candidate.toJSON() });
    }
  };
  peerConnection.ontrack = (event) => {
    remoteStream = event.streams[0] ?? null;
    attachRemoteStream();
  };
  peerConnection.onconnectionstatechange = () => {
    if (!peerConnection) return;
    if (peerConnection.connectionState === "connected") {
      callState.value = "active";
      startCallTimer();
    } else if (["failed", "disconnected", "closed"].includes(peerConnection.connectionState)) {
      if (callState.value !== "idle") {
        ElMessage.warning("通话连接已中断");
        cleanupCall();
      }
    }
  };
}

async function createOffer() {
  if (!peerConnection || !callInfo.value) return;
  clearResponseTimer();
  callState.value = "connecting";
  const offer = await peerConnection.createOffer();
  await peerConnection.setLocalDescription(offer);
  sendSignal(callInfo.value.appointmentId, "offer", { sdp: peerConnection.localDescription });
}

async function acceptOffer(payload: Record<string, unknown>) {
  if (!peerConnection || !callInfo.value) return;
  const sdp = payload.sdp as RTCSessionDescriptionInit | undefined;
  if (!sdp) return;
  await peerConnection.setRemoteDescription(new RTCSessionDescription(sdp));
  await flushPendingCandidates();
  const answer = await peerConnection.createAnswer();
  await peerConnection.setLocalDescription(answer);
  sendSignal(callInfo.value.appointmentId, "answer", { sdp: peerConnection.localDescription });
}

async function applyAnswer(payload: Record<string, unknown>) {
  if (!peerConnection) return;
  const sdp = payload.sdp as RTCSessionDescriptionInit | undefined;
  if (!sdp) return;
  await peerConnection.setRemoteDescription(new RTCSessionDescription(sdp));
  await flushPendingCandidates();
}

async function applyRemoteCandidate(payload: Record<string, unknown>) {
  const candidate = payload.candidate as RTCIceCandidateInit | undefined;
  if (!candidate) return;
  if (!peerConnection?.remoteDescription) {
    pendingCandidates.push(candidate);
    return;
  }
  await peerConnection.addIceCandidate(new RTCIceCandidate(candidate));
}

async function flushPendingCandidates() {
  if (!peerConnection?.remoteDescription) return;
  for (const candidate of pendingCandidates) {
    await peerConnection.addIceCandidate(new RTCIceCandidate(candidate));
  }
  pendingCandidates = [];
}

function attachRemoteStream() {
  if (!remoteStream) return;
  if (isVideo.value) {
    if (remoteVideo.value) remoteVideo.value.srcObject = remoteStream;
  } else if (remoteAudio.value) {
    remoteAudio.value.srcObject = remoteStream;
  }
}

function sendSignal(appointmentId: number, type: CallSignal["type"], payload: Record<string, unknown> = {}) {
  if (!client?.connected) return;
  client.publish({
    destination: "/app/appointment-call/signal",
    body: JSON.stringify({ appointmentId, type, payload }),
  });
}

function toggleMic() {
  micEnabled.value = !micEnabled.value;
  localStream?.getAudioTracks().forEach((track) => {
    track.enabled = micEnabled.value;
  });
}

function toggleCamera() {
  if (!isVideo.value) return;
  cameraEnabled.value = !cameraEnabled.value;
  localStream?.getVideoTracks().forEach((track) => {
    track.enabled = cameraEnabled.value;
  });
}

function hangup() {
  if (callInfo.value) sendSignal(callInfo.value.appointmentId, "end");
  cleanupCall();
}

function cleanupCall() {
  if (responseTimer) clearTimeout(responseTimer);
  if (callTimer) clearInterval(callTimer);
  responseTimer = null;
  callTimer = null;
  localStream?.getTracks().forEach((track) => track.stop());
  peerConnection?.close();
  localStream = null;
  remoteStream = null;
  peerConnection = null;
  pendingCandidates = [];
  if (localVideo.value) localVideo.value.srcObject = null;
  if (remoteVideo.value) remoteVideo.value.srcObject = null;
  if (remoteAudio.value) remoteAudio.value.srcObject = null;
  callInfo.value = null;
  callState.value = "idle";
  callSeconds.value = 0;
}

function startCallTimer() {
  if (callTimer) clearInterval(callTimer);
  callSeconds.value = 0;
  callTimer = setInterval(() => {
    callSeconds.value += 1;
  }, 1000);
}

function clearResponseTimer() {
  if (responseTimer) clearTimeout(responseTimer);
  responseTimer = null;
}

function disconnect() {
  if (removeCallRequestListener) {
    removeCallRequestListener();
    removeCallRequestListener = null;
  }
  cleanupCall();
  if (subscription) subscription.unsubscribe();
  subscription = null;
  client?.deactivate();
  client = null;
  connected.value = false;
}

onMounted(() => {
  connect();
  removeCallRequestListener = onAppointmentCallRequest((detail) => {
    void startCall(detail);
  });
});
onUnmounted(disconnect);
</script>

<template>
  <el-dialog
    :model-value="callState === 'incoming'"
    title="收到通话邀请"
    width="380px"
    :close-on-click-modal="false"
    :close-on-press-escape="false"
    @close="rejectIncoming"
  >
    <div class="incoming-call">
      <div class="call-icon">
        <el-icon :size="28"><VideoCamera v-if="isVideo" /><Phone v-else /></el-icon>
      </div>
      <strong>{{ callInfo?.peerName }}</strong>
      <p>{{ isVideo ? "邀请你进行视频沟通" : "邀请你进行语音沟通" }}</p>
      <small v-if="callInfo?.topic">{{ callInfo.topic }}</small>
    </div>
    <template #footer>
      <el-button @click="rejectIncoming">拒绝</el-button>
      <el-button type="primary" @click="acceptIncoming">接听</el-button>
    </template>
  </el-dialog>

  <div v-if="callVisible" class="call-overlay">
    <div class="call-panel" :class="{ 'voice-call': !isVideo }">
      <video v-if="isVideo" ref="remoteVideo" class="remote-video" autoplay playsinline />
      <audio ref="remoteAudio" autoplay />
      <div v-if="!isVideo" class="voice-stage">
        <div class="voice-avatar">{{ callInfo?.peerName?.slice(0, 1) || "通" }}</div>
        <strong>{{ callInfo?.peerName }}</strong>
        <span>{{ stateLabel }}</span>
      </div>
      <video v-if="isVideo" ref="localVideo" class="local-video" autoplay muted playsinline />
      <div v-if="isVideo" class="call-state">{{ stateLabel }}</div>
      <div class="call-controls">
        <el-button circle @click="toggleMic">{{ micEnabled ? "静音" : "取消静音" }}</el-button>
        <el-button v-if="isVideo" circle @click="toggleCamera">{{ cameraEnabled ? "关摄像头" : "开摄像头" }}</el-button>
        <el-button type="danger" circle :icon="CloseBold" @click="hangup">挂断</el-button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.incoming-call { display: flex; flex-direction: column; align-items: center; gap: 8px; padding: 12px 0 18px; text-align: center; }
.call-icon { width: 64px; height: 64px; display: flex; align-items: center; justify-content: center; border-radius: 50%; color: #fff; background: var(--mb-primary); margin-bottom: 6px; }
.incoming-call strong { font-size: 18px; color: var(--mb-text); }
.incoming-call p { margin: 0; color: var(--mb-text-secondary); }
.incoming-call small { color: var(--mb-text-muted); }
.call-overlay { position: fixed; inset: 0; z-index: 3000; display: flex; align-items: center; justify-content: center; padding: 24px; background: rgba(12, 20, 18, 0.82); backdrop-filter: blur(8px); }
.call-panel { position: relative; width: min(920px, 100%); aspect-ratio: 16 / 10; overflow: hidden; border-radius: 20px; background: #111816; box-shadow: 0 24px 80px rgba(0, 0, 0, 0.45); }
.call-panel.voice-call { aspect-ratio: auto; min-height: 420px; }
.remote-video { width: 100%; height: 100%; object-fit: cover; background: #111816; }
.local-video { position: absolute; right: 18px; top: 18px; width: 180px; aspect-ratio: 4 / 3; object-fit: cover; border-radius: 12px; border: 2px solid rgba(255,255,255,.45); background: #222; }
.voice-stage { min-height: 420px; display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 12px; color: #fff; }
.voice-avatar { width: 100px; height: 100px; display: flex; align-items: center; justify-content: center; border-radius: 50%; font-size: 40px; font-weight: 700; background: var(--mb-primary); }
.voice-stage span, .call-state { color: rgba(255,255,255,.78); font-size: 14px; }
.call-state { position: absolute; left: 20px; top: 18px; padding: 6px 12px; border-radius: 999px; background: rgba(0,0,0,.45); }
.call-controls { position: absolute; left: 50%; bottom: 22px; transform: translateX(-50%); display: flex; gap: 12px; padding: 10px 14px; border-radius: 999px; background: rgba(0,0,0,.48); }
.call-controls :deep(.el-button) { min-width: 54px; }
@media (max-width: 680px) { .call-overlay { padding: 10px; } .call-panel { aspect-ratio: auto; min-height: 72vh; } .local-video { width: 110px; right: 10px; top: 10px; } .call-controls { bottom: 14px; flex-wrap: wrap; justify-content: center; width: calc(100% - 20px); border-radius: 14px; } }
</style>
