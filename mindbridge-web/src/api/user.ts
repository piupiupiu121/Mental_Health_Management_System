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
