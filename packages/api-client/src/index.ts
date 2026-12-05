/**
 * 两端共用的 API 契约层。
 *
 * `./generated` 由 `pnpm gen:api` 从 docs/openapi/vt-api.yaml 生成（不入库），
 * 这里只做再导出与运行时配置封装。
 */
import { Configuration } from "./generated";

export * from "./generated";

/** 两端 Token 分开存放，避免用户端与后台在同一浏览器互相覆盖。 */
export const TOKEN_KEYS = {
  user: "vt.user.token",
  admin: "vt.admin.token",
} as const;

export const REFRESH_TOKEN_KEYS = {
  user: "vt.user.refresh",
  admin: "vt.admin.refresh",
} as const;

export const CLIENT_TYPE = {
  user: "user",
  admin: "admin",
} as const;

/**
 * 生成客户端的运行时配置。
 *
 * basePath 留空：开发期走 Vite 代理（/api → 8080），生产走 nginx 同源，
 * 因此前端代码里不应出现任何主机名。
 */
export function createApiConfig(readToken: () => string | null): Configuration {
  return new Configuration({
    basePath: "",
    accessToken: () => readToken() ?? "",
  });
}

/** 统一响应：code 非 0 时抛出，调用方按 code 决定交互。 */
export interface ApiResult<T> {
  code: number;
  message: string;
  i18nKey?: string;
  data?: T;
  traceId: string;
}

export class ApiError extends Error {
  readonly code: number;
  readonly i18nKey?: string;
  readonly traceId: string;

  constructor(result: ApiResult<unknown>) {
    super(result.message);
    this.name = "ApiError";
    this.code = result.code;
    this.i18nKey = result.i18nKey;
    this.traceId = result.traceId;
  }
}

export function unwrap<T>(result: ApiResult<T>): T {
  if (result.code !== 0) {
    throw new ApiError(result);
  }
  return result.data as T;
}
