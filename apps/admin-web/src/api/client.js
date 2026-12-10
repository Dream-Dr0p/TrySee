import { AdminAuthApi, AdminInterestApi, AdminVideoApi, TOKEN_KEYS, createApiClient } from "@vt/api-client";

/**
 * 管理端 HTTP 出口。basePath 留空，靠 Vite 代理（开发）或 nginx（生产）转发到 /api。
 * Token 由 createApiClient 里的读取函数动态提供，登录后无需重建实例。
 */
export const adminClient = createApiClient(() => localStorage.getItem(TOKEN_KEYS.admin));

export const adminAuthApi = new AdminAuthApi(adminClient);
export const adminInterestApi = new AdminInterestApi(adminClient);
export const adminVideoApi = new AdminVideoApi(adminClient);
