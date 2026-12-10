import { createRouter, createWebHistory } from "vue-router";
import { REFRESH_TOKEN_KEYS, TOKEN_KEYS, unwrap } from "@vt/api-client";
import { userProfileApi } from "../api/client";

const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: "/",
      name: "user-feed",
      component: () => import("../views/FeedView.vue"),
    },
    {
      path: "/login",
      name: "user-login",
      component: () => import("../views/LoginView.vue"),
      meta: { public: true },
    },
    {
      path: "/profile-setup",
      name: "user-profile-setup",
      component: () => import("../views/ProfileSetupView.vue"),
    },
    {
      path: "/upload",
      name: "user-upload",
      component: () => import("../views/UploadView.vue"),
    },
    {
      path: "/my-videos",
      name: "user-my-videos",
      component: () => import("../views/MyVideosView.vue"),
    },
  ],
});

function clearTokens() {
  localStorage.removeItem(TOKEN_KEYS.user);
  localStorage.removeItem(REFRESH_TOKEN_KEYS.user);
}

// 无 Token 一律回登录；资料未完成先跳 /profile-setup
router.beforeEach(async (to) => {
  const token = localStorage.getItem(TOKEN_KEYS.user);
  if (!to.meta.public && !token) {
    return { name: "user-login" };
  }
  if (to.name === "user-login" && token) {
    return { name: "user-feed" };
  }
  if (token && to.name !== "user-profile-setup") {
    try {
      const profile = unwrap(await userProfileApi.getMyProfile());
      if (!profile.profileCompleted) {
        return { name: "user-profile-setup" };
      }
    } catch (error) {
      const code = error?.response?.body?.code;
      if (code === 2001 || code === 2003) {
        clearTokens();
        return { name: "user-login" };
      }
    }
  }
  return true;
});

export default router;
