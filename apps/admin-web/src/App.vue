<script setup lang="ts">
import { RouterView, useRouter } from "vue-router";
import { ElButton } from "element-plus";
import { TOKEN_KEYS } from "@vt/api-client";

const router = useRouter();
const isLogin = () => router.currentRoute.value.name === "admin-login";
</script>

<template>
  <div class="admin-shell">
    <header class="admin-header">
      <h1>视探 · 管理后台</h1>
      <span class="admin-sub">
        {{ isLogin() ? "未登录" : `Token 键 ${TOKEN_KEYS.admin}` }}
      </span>
    </header>

    <main class="admin-main">
      <RouterView />
    </main>
  </div>
</template>
