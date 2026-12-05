import { createRouter, createWebHistory } from "vue-router";

/**
 * 迭代 0 只有三条路由；守卫先占位，迭代 1 接入登录态后启用。
 * 命名前缀 user- 便于后续埋点与权限配置区分端。
 */
const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: "/", name: "user-feed", component: () => import("../views/FeedView.vue") },
    { path: "/login", name: "user-login", component: () => import("../views/LoginView.vue") },
    {
      path: "/profile-setup",
      name: "user-profile-setup",
      component: () => import("../views/ProfileSetupView.vue"),
    },
  ],
});

// 迭代 1：在这里加 requiresAuth / profileCompleted 守卫
export default router;
