import { TOKEN_KEYS, UserSmsApi, createApiConfig } from "@vt/api-client";

/**
 * 用户端 HTTP 出口。与后台共用同一套生成代码，但 Token 键、basePath 配置各自独立。
 */
export const userSmsApi = new UserSmsApi(
  createApiConfig(() => localStorage.getItem(TOKEN_KEYS.user)),
);
