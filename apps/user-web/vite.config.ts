import { defineConfig } from "vite";
import vue from "@vitejs/plugin-vue";

// 开发期直接代理到后端，避免 CORS；生产由 nginx 统一入口转发
export default defineConfig({
  plugins: [vue()],
  server: {
    port: 5173,
    proxy: {
      "/api": {
        target: "http://localhost:8080",
        changeOrigin: true,
      },
    },
  },
});
