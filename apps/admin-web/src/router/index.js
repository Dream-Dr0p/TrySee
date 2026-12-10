import { createRouter, createWebHistory } from "vue-router";
import { TOKEN_KEYS } from "@vt/api-client";

const router = createRouter({
  history: createWebHistory("/admin/"),
  routes: [
    {
      path: "/login",
      name: "admin-login",
      component: () => import("../views/LoginView.vue"),
      meta: { public: true },
    },
    { path: "/", name: "admin-home", component: () => import("../views/HomeView.vue") },
    {
      path: "/interests",
      name: "admin-interests",
      component: () => import("../views/InterestTagsView.vue"),
    },
    {
      path: "/videos",
      name: "admin-videos",
      component: () => import("../views/ReviewVideosView.vue"),
    },
  ],
});

// 最小守卫：无 Token 一律回登录；已登录访问 /login 直接进首页
router.beforeEach((to) => {
  const hasToken = Boolean(localStorage.getItem(TOKEN_KEYS.admin));
  if (!to.meta.public && !hasToken) {
    return { name: "admin-login" };
  }
  if (to.name === "admin-login" && hasToken) {
    return { name: "admin-home" };
  }
  return true;
});

export default router;
