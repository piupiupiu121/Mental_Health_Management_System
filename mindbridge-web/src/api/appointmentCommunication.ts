import request from "./index";
import type { ApiResponse } from "./index";

export interface AppointmentCommunicationMessage {
  id: number;
  appointmentId: number;
  senderType: "user" | "counselor" | "system";
  content: string;
  mine: boolean;
  isRead: number;
  createTime: string;
}

export interface AppointmentCommunicationDetail {
  appointmentId: number;
  myRole: "user" | "counselor";
  peerName: string;
  status: string;
  topic: string;
  appointmentDate: string;
  startTime: string;
  endTime: string;
  messages: AppointmentCommunicationMessage[];
}

export function getAppointmentCommunicationMessages(appointmentId: number): Promise<ApiResponse<AppointmentCommunicationDetail>> {
  return request.get(`/api/appointment-comm/${appointmentId}/messages`).then((res) => res.data);
}

export function markAppointmentCommunicationRead(appointmentId: number): Promise<ApiResponse<number>> {
  return request.post(`/api/appointment-comm/${appointmentId}/read`).then((res) => res.data);
}

export function getAppointmentCommunicationUnreadCount(): Promise<ApiResponse<{ count: number }>> {
  return request.get("/api/appointment-comm/unread-count").then((res) => res.data);
}
