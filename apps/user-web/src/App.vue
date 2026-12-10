<script setup lang="ts">
import { RouterLink, RouterView } from "vue-router";
</script>

<template>
  <div class="min-h-screen bg-[var(--vt-color-bg)]">
    <header class="flex items-center justify-between px-6 py-4">
      <RouterLink to="/" class="text-lg font-semibold text-[var(--vt-color-text)]">视探</RouterLink>
      <span class="text-xs text-[var(--vt-color-text-disabled)]">迭代 1 · 账号与画像</span>
    </header>

    <RouterView />

    <nav
      class="fixed inset-x-0 bottom-0 flex justify-around border-t border-[var(--vt-color-border)] bg-[var(--vt-color-surface)] py-3 text-xs"
    >
      <RouterLink to="/" class="text-[var(--vt-color-text-secondary)]">推荐</RouterLink>
      <RouterLink to="/login" class="text-[var(--vt-color-text-secondary)]">登录</RouterLink>
      <RouterLink to="/profile-setup" class="text-[var(--vt-color-text-secondary)]">资料</RouterLink>
    </nav>
  </div>
</template>
