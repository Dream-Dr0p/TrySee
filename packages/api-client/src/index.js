/**
 * 两端共用的 API 契约层。
 *
 * `./generated` 由 `pnpm gen:api` 从 docs/openapi/vt-api.yaml 生成（不入库），
 * 这里只做再导出与运行时配置封装。生成器的 javascript 模板基于 superagent。
 */
import ApiClient from "./generated/ApiClient.js";

export { default as ApiClient } from "./generated/ApiClient.js";
export {
  AdminAuthApi,
  AdminInterestApi,
  AdminVideoApi,
  InterestTagApi,
  UserAuthApi,
  UserFeedApi,
  UserInteractionApi,
  UserProfileApi,
  UserRecommendProfileApi,
  UserSmsApi,
  UserVideoApi,
} from "./generated/index.js";

/** 两端 Token 分开存放，避免用户端与后台在同一浏览器互相覆盖。 */
export const TOKEN_KEYS = {
  user: "vt.user.token",
  admin: "vt.admin.token",
};

export const REFRESH_TOKEN_KEYS = {
  user: "vt.user.refresh",
  admin: "vt.admin.refresh",
};

/**
 * 生成客户端的运行时配置。
 *
 * basePath 传空串：开发期走 Vite 代理（/api → 8080），生产走 nginx 同源，
 * 因此前端代码里不应出现任何主机名。accessToken 传函数，每次请求现取，登录后无需重建实例。
 */
export function createApiClient(readToken) {
  const client = new ApiClient("");
  client.authentications.bearerAuth.accessToken = () => readToken() ?? "";
  return client;
}

export class ApiError extends Error {
  constructor(result) {
    super(result.message);
    this.name = "ApiError";
    this.code = result.code;
    this.i18nKey = result.i18nKey;
    this.traceId = result.traceId;
  }
}

/** 统一响应：code 非 0 时抛出，调用方按 code 决定交互。 */
export function unwrap(result) {
  if (result.code !== 0) {
    throw new ApiError(result);
  }
  return result.data;
}

/** 把 superagent 的拒绝（401/403 等）翻译成 ApiError，后端错误体结构与成功一致。 */
export function toApiError(error) {
  const body = error?.response?.body;
  if (body && typeof body.code === "number") {
    return new ApiError(body);
  }
  return error instanceof Error ? error : new Error("网络异常");
}
