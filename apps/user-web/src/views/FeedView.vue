<script setup>
import { onMounted, ref } from "vue";
import { useRouter } from "vue-router";
import { REFRESH_TOKEN_KEYS, TOKEN_KEYS, unwrap } from "@vt/api-client";
import { userAuthApi, userProfileApi } from "../api/client";

const router = useRouter();
const profile = ref(null);

onMounted(async () => {
  try {
    profile.value = unwrap(await userProfileApi.getMyProfile());
  } catch {
    profile.value = null;
  }
});

async function logout() {
  try {
    await userAuthApi.userLogout();
  } catch {
    // 服务端已失效也继续清本地
  } finally {
    localStorage.removeItem(TOKEN_KEYS.user);
    localStorage.removeItem(REFRESH_TOKEN_KEYS.user);
    await router.push("/login");
  }
}
</script>

<template>
  <main class="mx-auto max-w-md space-y-4 px-6 py-6">
    <section
      class="space-y-3 rounded-[var(--vt-radius-lg)] bg-[var(--vt-color-surface)] p-5 shadow-[var(--vt-shadow-card)]"
    >
      <div v-if="profile" class="flex items-center gap-3">
        <img
          v-if="profile.avatarUrl"
          :src="profile.avatarUrl"
          alt="头像"
          class="h-14 w-14 rounded-full object-cover"
        />
        <div v-else class="flex h-14 w-14 items-center justify-center rounded-full bg-[var(--vt-color-bg)] text-xs text-[var(--vt-color-text-secondary)]">
          无头像
        </div>
        <div>
          <h2 class="text-base font-medium">{{ profile.nickname }}</h2>
          <p class="text-xs text-[var(--vt-color-text-secondary)]">{{ profile.bio || "这个人很神秘" }}</p>
        </div>
      </div>

      <div v-if="profile" class="flex flex-wrap gap-2">
        <span
          v-for="tag in profile.interests"
          :key="tag.publicId"
          class="rounded-[var(--vt-radius-pill)] bg-[var(--vt-color-bg)] px-3 py-1 text-xs text-[var(--vt-color-text-secondary)]"
        >
          {{ tag.name }}<template v-if="!tag.enabled">（已停用）</template>
        </span>
      </div>

      <p class="text-sm text-[var(--vt-color-text-secondary)]">
        推荐流将在迭代 2 接入；这里先验证「登录 → 资料 → 兴趣 → 头像」全链路。
      </p>

      <button
        type="button"
        class="w-full rounded-[var(--vt-radius-pill)] border border-[var(--vt-color-border)] px-6 py-3 text-sm font-medium text-[var(--vt-color-text-secondary)]"
        @click="logout"
      >
        退出登录
      </button>
    </section>
  </main>
</template>
