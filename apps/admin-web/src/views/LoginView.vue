<script setup lang="ts">
import { reactive, ref } from "vue";
import { useRouter } from "vue-router";
import { ElButton, ElCard, ElForm, ElFormItem, ElInput, ElMessage } from "element-plus";
import { ApiError, REFRESH_TOKEN_KEYS, TOKEN_KEYS, unwrap } from "@vt/api-client";
import type { AuthToken } from "@vt/api-client";
import { adminAuthApi } from "../api/client";

const router = useRouter();
const loading = ref(false);

// 迭代 0 预填种子账号，方便本地联调；迭代 1 清空
const form = reactive({ username: "superadmin", password: "admin123" });

async function submit() {
  loading.value = true;
  try {
    const response = await adminAuthApi.adminLogin({ adminLoginRequest: { ...form } });
    const token = unwrap<AuthToken>(response.data);
    localStorage.setItem(TOKEN_KEYS.admin, token.accessToken);
    localStorage.setItem(REFRESH_TOKEN_KEYS.admin, token.refreshToken);
    ElMessage.success("登录成功");
    await router.push("/");
  } catch (error) {
    if (error instanceof ApiError) {
      ElMessage.error(`${error.message}（${error.code}）`);
    } else {
      ElMessage.error(error instanceof Error ? error.message : "登录失败");
    }
  } finally {
    loading.value = false;
  }
}
</script>

<template>
  <div class="login-wrap">
    <ElCard shadow="never" class="login-card">
      <h2 class="login-title">管理后台登录</h2>
      <p class="login-hint">独立账号体系，无注册入口</p>

      <ElForm label-width="64px" @submit.prevent="submit">
        <ElFormItem label="账号">
          <ElInput v-model="form.username" autocomplete="username" />
        </ElFormItem>
        <ElFormItem label="密码">
          <ElInput v-model="form.password" type="password" show-password autocomplete="current-password" />
        </ElFormItem>
        <ElButton type="primary" :loading="loading" native-type="submit" class="login-submit">
          登录
        </ElButton>
      </ElForm>
    </ElCard>
  </div>
</template>

<style scoped>
.login-wrap {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 100vh;
  padding: var(--vt-space-4);
}

.login-card {
  width: 360px;
}

.login-title {
  margin: 0 0 var(--vt-space-1);
  font-size: 18px;
}

.login-hint {
  margin: 0 0 var(--vt-space-4);
  font-size: 12px;
  color: var(--vt-color-text-secondary);
}

.login-submit {
  width: 100%;
}
</style>
