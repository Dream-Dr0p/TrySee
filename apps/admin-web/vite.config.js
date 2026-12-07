import { defineConfig } from "vite";
import vue from "@vitejs/plugin-vue";

// 管理端独立端口与独立入口，不与用户端共用任何运行时状态
export default defineConfig({
  plugins: [vue()],
  // 生产挂在 nginx 的 /admin/ 下；开发期同样带上前缀，保证路径行为一致
  base: "/admin/",
  server: {
    port: 5174,
    proxy: {
      "/api": {
        target: "http://localhost:8080",
        changeOrigin: true,
      },
    },
  },
});
