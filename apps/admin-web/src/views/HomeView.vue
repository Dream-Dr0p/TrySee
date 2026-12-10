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
        迭代 1 已开放词表管理：可新增、改名、停用/启用兴趣词，不提供删除。
      </p>
      <p class="home-line">
        迭代 2 已开放视频审核：待审队列、预览、通过/拒绝/下架（均写审计日志）。
      </p>

      <ElButton type="primary" @click="router.push('/interests')">进入词表管理</ElButton>
      <ElButton type="primary" plain @click="router.push('/videos')">进入视频审核</ElButton>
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
