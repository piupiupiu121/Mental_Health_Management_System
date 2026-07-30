import request from "./index";
import type { ApiResponse } from "./index";

/** 验证码响应 */
export interface CaptchaResponse {
  uuid: string;
  image: string;
}

/** 登录响应 */
export interface LoginResponse {
  token: string;
  role: string;
  username: string;
}

/** 登录请求参数 */
export interface LoginParams {
  username: string;
  password: string;
  captchaUuid: string;
  captchaCode: string;
}

/** 注册请求参数 */
export interface RegisterParams {
  username: string;
  password: string;
  phone: string;
  email: string;
  emailCode: string;
}

/** 发送邮箱验证码请求参数 */
export interface SendEmailCodeParams {
  email: string;
}

/**
 * 获取图形验证码
 */
export function getCaptcha(): Promise<ApiResponse<CaptchaResponse>> {
  return request.get("/api/user/captcha").then((res) => res.data);
}

/**
 * 用户登录
 */
export function login(params: LoginParams): Promise<ApiResponse<LoginResponse>> {
  return request.post("/api/user/login", params).then((res) => res.data);
}

/**
 * 用户注册
 */
export function register(params: RegisterParams): Promise<ApiResponse<void>> {
  return request.post("/api/user/register", params).then((res) => res.data);
}

/**
 * 发送邮箱验证码
 */
export function sendEmailCode(params: SendEmailCodeParams): Promise<ApiResponse<void>> {
  return request.post("/api/user/send-email-code", params).then((res) => res.data);
}

/* ===== 个人中心 ===== */

export interface UserProfile {
  userId: number;
  username: string;
  nickname: string;
  phone: string;
  email: string;
  role: string;
  createTime: string;
  lastLoginTime: string;
  anonymousMode: boolean;
}

export interface UserStats {
  chatCount: number;
  checkinDays: number;
  assessmentCount: number;
}

export interface ChangePasswordParams {
  oldPassword: string;
  newPassword: string;
}

export interface UpdateProfileParams {
  nickname: string;
  email: string;
}

export function getProfile() {
  return request.get("/api/user/profile").then(r => r.data);
}

export function updateProfile(params: UpdateProfileParams) {
  return request.put("/api/user/profile", params).then(r => r.data);
}

export function changePassword(params: ChangePasswordParams) {
  return request.put("/api/user/change-password", params).then(r => r.data);
}

export function getUserStats() {
  return request.get("/api/user/stats").then(r => r.data);
}


/**
 * Upload avatar
 */
export function uploadAvatar(file: File): Promise<ApiResponse<string>> {
  const formData = new FormData();
  formData.append("avatarFile", file);
  return request.post("/api/user/profile/avatar", formData, {
    headers: { "Content-Type": "multipart/form-data" },
  }).then((res) => res.data);
}
export function exportUserData() {
  return request.get("/api/user/export-data").then(r => r.data);
}

export function deactivateAccount() {
  return request.put("/api/user/deactivate").then(r => r.data);
}
