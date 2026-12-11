import {
  InterestTagApi,
  TOKEN_KEYS,
  UserAuthApi,
  UserFeedApi,
  UserInteractionApi,
  UserProfileApi,
  UserRecommendProfileApi,
  UserSmsApi,
  UserVideoApi,
  createApiClient,
} from "@vt/api-client";

/**
 * 用户端 HTTP 出口。Token 键与后台独立，登录后由读取函数动态注入。
 */
export const userClient = createApiClient(() => localStorage.getItem(TOKEN_KEYS.user));

export const userSmsApi = new UserSmsApi(userClient);
export const userAuthApi = new UserAuthApi(userClient);
export const userProfileApi = new UserProfileApi(userClient);
export const interestTagApi = new InterestTagApi(userClient);
export const userVideoApi = new UserVideoApi(userClient);
export const userFeedApi = new UserFeedApi(userClient);
export const userInteractionApi = new UserInteractionApi(userClient);
export const userRecommendProfileApi = new UserRecommendProfileApi(userClient);
