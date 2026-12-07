import { TOKEN_KEYS, UserSmsApi, createApiClient } from "@vt/api-client";

/**
 * 用户端 HTTP 出口。与后台共用同一套生成代码，但 Token 键与实例彼此独立。
 */
export const userClient = createApiClient(() => localStorage.getItem(TOKEN_KEYS.user));

export const userSmsApi = new UserSmsApi(userClient);
