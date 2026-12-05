<script setup lang="ts">
import { computed } from "vue";
import { useRouter } from "vue-router";
import { ElButton, ElCard, ElTag } from "element-plus";
import { REFRESH_TOKEN_KEYS, TOKEN_KEYS } from "@vt/api-client";

const router = useRouter();

const token = computed(() => localStorage.getItem(TOKEN_KEYS.admin) ?? "");
const maskedToken = computed(() =>
  token.value ? `${token.value.slice(0, 24)}…（${token.value.length} 字符）` : "无",
);

function logout() {
  localStorage.removeItem(TOKEN_KEYS.admin);
  localStorage.removeItem(REFRESH_TOKEN_KEYS.admin);
  void router.push("/login");
}
</script>

<template>
  <div class="home">
    <ElCard shadow="never">
      <template #header>
        <div class="home-head">
          <span>已登录</span>
          <ElTag type="success" size="small">admin</ElTag>
        </div>
      </template>

      <p class="home-line">当前 accessToken：{{ maskedToken }}</p>
      <p class="home-line">
        迭代 0 只验证「登录 → 存 Token → 携带 Token 调受保护接口」这条链路，
        审核台与词表管理从迭代 1 开始。
      </p>

      <ElButton @click="logout">退出登录</ElButton>
    </ElCard>
  </div>
</template>

<style scoped>
.home {
  max-width: 640px;
  margin: 0 auto;
  padding: var(--vt-space-6) var(--vt-space-4);
}

.home-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.home-line {
  margin: 0 0 var(--vt-space-3);
  font-size: 13px;
  color: var(--vt-color-text-secondary);
  word-break: break-all;
}
</style>
