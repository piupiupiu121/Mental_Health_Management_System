import axios from "axios";
import { ElMessage } from "element-plus";
import type { AxiosInstance, AxiosError, InternalAxiosRequestConfig } from "axios";

/**
 * 后端接口基地址：
 * - 开发环境留空，请求走 Vite 代理（vite.config.ts 中 /api -> http://localhost:8081）
 * - 也可通过环境变量 VITE_API_BASE_URL 覆盖（如部署到独立域名时）
 */
const BASE_URL = (import.meta.env.VITE_API_BASE_URL as string | undefined) || "";

/** 统一响应格式 */
interface ApiResponse<T = unknown> {
  code: number;
  msg: string;
  data: T;
}

/**
 * 创建 Axios 实例
 */
const request: AxiosInstance = axios.create({
  baseURL: BASE_URL,
  timeout: 15000,
  headers: {
    "Content-Type": "application/json;charset=utf-8",
  },
});

/** 请求拦截器：自动携带 JWT Token */
request.interceptors.request.use(
  (config: InternalAxiosRequestConfig) => {
    const token = localStorage.getItem("token");
    if (token && config.headers) {
      config.headers.Authorization = `Bearer ${token}`;
    }
    return config;
  },
  (error: AxiosError) => {
    return Promise.reject(error);
  }
);

/** 响应拦截器：统一错误处理 */
request.interceptors.response.use(
  (response) => {
    const res = response.data as ApiResponse;
    // 业务状态码不为 200 时提示错误
    if (res.code !== 200) {
      ElMessage.error(res.msg || "请求失败");
      return Promise.reject(new Error(res.msg));
    }
    return response;
  },
  (error: AxiosError) => {
    if (error.response) {
      const status = error.response.status;
      switch (status) {
        case 401:
          ElMessage.error("登录已过期，请重新登录");
          localStorage.removeItem("token");
          localStorage.removeItem("username");
          localStorage.removeItem("role");
          localStorage.removeItem("avatar");
          if (window.location.pathname !== "/login") {
            window.location.href = "/login";
          }
          break;
        case 403:
          ElMessage.error("没有权限访问");
          break;
        case 404:
          ElMessage.error("请求的资源不存在");
          break;
        case 500:
          ElMessage.error("服务器内部错误");
          break;
        default:
          ElMessage.error(`请求失败 (${status})`);
      }
    } else if (error.message.includes("timeout")) {
      ElMessage.error("请求超时，请检查网络");
    } else {
      ElMessage.error("无法连接服务器，请确认后端服务已启动（http://localhost:8081）");
    }
    return Promise.reject(error);
  }
);

export default request;
export type { ApiResponse };
