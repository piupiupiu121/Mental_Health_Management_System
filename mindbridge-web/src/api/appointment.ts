import request, { type ApiResponse } from "./index";

export type AppointmentStatus = "pending" | "confirmed" | "completed" | "cancelled";
export type ConsultationType = "text" | "voice" | "video";

export interface AppointmentCounselor {
  id: number;
  username: string;
  nickname: string;
  avatar?: string | null;
  specialties: string[];
  introduction?: string | null;
  experienceYears: number;
  consultationModes: ConsultationType[];
  scheduleConfigured: boolean;
}

export interface AppointmentRecord {
  id: number;
  userId: number;
  userName: string;
  counselorId: number;
  counselorName: string;
  counselorAvatar?: string | null;
  appointmentDate: string;
  startTime: string;
  endTime: string;
  consultationType: ConsultationType;
  topic: string;
  contactPreference?: string | null;
  status: AppointmentStatus;
  userNote?: string | null;
  counselorNote?: string | null;
  createTime: string;
}

export interface AvailableSlot {
  startTime: string;
  endTime: string;
  label: string;
}

export interface CreateAppointmentPayload {
  counselorId: number;
  appointmentDate: string;
  startTime: string;
  endTime: string;
  consultationType: ConsultationType;
  topic: string;
  contactPreference?: string;
  userNote?: string;
}

export interface CounselorProfile {
  counselorId: number;
  nickname: string;
  avatar?: string | null;
  specialties: string[];
  introduction?: string | null;
  experienceYears: number;
  consultationModes: ConsultationType[];
  updateTime?: string | null;
}

export interface UpdateCounselorProfilePayload {
  specialties?: string;
  introduction?: string;
  experienceYears?: number;
  consultationModes?: string;
}

export interface CounselorScheduleItem {
  id?: number;
  weekday: number;
  startTime: string;
  endTime: string;
  enabled: boolean;
}

export interface AppointmentNotification {
  id: number;
  appointmentId?: number | null;
  type: string;
  title: string;
  content: string;
  isRead: boolean;
  createTime: string;
}

export function getAppointmentCounselors(): Promise<ApiResponse<AppointmentCounselor[]>> {
  return request.get("/api/appointments/counselors").then((res) => res.data);
}

export function getAvailableSlots(counselorId: number, date: string): Promise<ApiResponse<AvailableSlot[]>> {
  return request
    .get(`/api/appointments/counselors/${counselorId}/slots`, { params: { date } })
    .then((res) => res.data);
}

export function getMyAppointments(): Promise<ApiResponse<AppointmentRecord[]>> {
  return request.get("/api/appointments/mine").then((res) => res.data);
}

export function createAppointment(payload: CreateAppointmentPayload): Promise<ApiResponse<AppointmentRecord>> {
  return request.post("/api/appointments", payload).then((res) => res.data);
}

export function cancelAppointment(id: number): Promise<ApiResponse<void>> {
  return request.put(`/api/appointments/${id}/cancel`).then((res) => res.data);
}

export function getCounselorAppointments(status?: AppointmentStatus | "all"): Promise<ApiResponse<AppointmentRecord[]>> {
  return request
    .get("/api/appointments/counselor/list", { params: status && status !== "all" ? { status } : undefined })
    .then((res) => res.data);
}

export function confirmAppointment(id: number): Promise<ApiResponse<void>> {
  return request.put(`/api/appointments/${id}/confirm`).then((res) => res.data);
}

export function completeAppointment(id: number): Promise<ApiResponse<void>> {
  return request.put(`/api/appointments/${id}/complete`).then((res) => res.data);
}

export function cancelAppointmentByCounselor(id: number, reason?: string): Promise<ApiResponse<void>> {
  return request.put(`/api/appointments/${id}/cancel-by-counselor`, { reason }).then((res) => res.data);
}

export function getCounselorProfile(): Promise<ApiResponse<CounselorProfile>> {
  return request.get("/api/appointments/counselor/profile").then((res) => res.data);
}

export function updateCounselorProfile(payload: UpdateCounselorProfilePayload): Promise<ApiResponse<void>> {
  return request.put("/api/appointments/counselor/profile", payload).then((res) => res.data);
}

export function getCounselorSchedule(): Promise<ApiResponse<CounselorScheduleItem[]>> {
  return request.get("/api/appointments/counselor/schedule").then((res) => res.data);
}

export function saveCounselorSchedule(items: CounselorScheduleItem[]): Promise<ApiResponse<void>> {
  return request.put("/api/appointments/counselor/schedule", { items }).then((res) => res.data);
}

export function getAppointmentNotifications(limit = 20): Promise<ApiResponse<AppointmentNotification[]>> {
  return request.get("/api/appointments/notifications", { params: { limit } }).then((res) => res.data);
}

export function getAppointmentUnreadCount(): Promise<ApiResponse<{ count: number }>> {
  return request.get("/api/appointments/notifications/unread-count").then((res) => res.data);
}

export function markAppointmentNotificationRead(id: number): Promise<ApiResponse<void>> {
  return request.put(`/api/appointments/notifications/${id}/read`).then((res) => res.data);
}

export function markAllAppointmentNotificationsRead(): Promise<ApiResponse<void>> {
  return request.put("/api/appointments/notifications/read-all").then((res) => res.data);
}
