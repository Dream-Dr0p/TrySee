import axios from "axios";
import { AdminAuthApi, ApiError, TOKEN_KEYS, createApiConfig } from "@vt/api-client";

/**
 * 管理端 HTTP 出口：
 * - basePath 留空，靠 Vite 代理（开发）或 nginx（生产）转发到 /api
 * - 后端 401/403 的错误体也符合统一结构，这里统一翻译成 ApiError，页面按 code 处理
 */
export const adminHttp = axios.create();

adminHttp.interceptors.response.use(
  (response) => response,
  (error) => {
    const body = error?.response?.data;
    if (body && typeof body.code === "number") {
      return Promise.reject(new ApiError(body));
    }
    return Promise.reject(error instanceof Error ? error : new Error("网络异常"));
  },
);

export const adminAuthApi = new AdminAuthApi(
  createApiConfig(() => localStorage.getItem(TOKEN_KEYS.admin)),
  "",
  adminHttp,
);
