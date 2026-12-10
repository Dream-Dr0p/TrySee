<script setup>
import { ref } from "vue";
import { useRouter } from "vue-router";
import {
  ApiError,
  REFRESH_TOKEN_KEYS,
  TOKEN_KEYS,
  toApiError,
  unwrap,
} from "@vt/api-client";
import { userAuthApi, userSmsApi } from "../api/client";

const router = useRouter();
const phone = ref("13800138000");
const code = ref("");
const sending = ref(false);
const submitting = ref(false);
const tip = ref("");

async function sendCode() {
  sending.value = true;
  tip.value = "";
  try {
    const body = await userSmsApi.sendSmsCode({ phone: phone.value, scene: "LOGIN" });
    unwrap(body);
    tip.value = "验证码已发送（开发环境固定 123456，5 分钟内有效）";
  } catch (error) {
    const apiError = toApiError(error);
    tip.value =
      apiError instanceof ApiError ? `${apiError.message}（${apiError.code}）` : "网络异常，请稍后重试";
  } finally {
    sending.value = false;
  }
}

async function submit() {
  submitting.value = true;
  tip.value = "";
  try {
    const body = await userAuthApi.userLogin({ phone: phone.value, code: code.value });
    const token = unwrap(body);
    localStorage.setItem(TOKEN_KEYS.user, token.accessToken);
    localStorage.setItem(REFRESH_TOKEN_KEYS.user, token.refreshToken);
    await router.push(token.profileCompleted ? "/" : "/profile-setup");
  } catch (error) {
    const apiError = toApiError(error);
    tip.value =
      apiError instanceof ApiError ? `${apiError.message}（${apiError.code}）` : "网络异常，请稍后重试";
  } finally {
    submitting.value = false;
  }
}
</script>

<template>
  <main class="mx-auto max-w-md space-y-4 px-6 py-6">
    <section
      class="space-y-4 rounded-[var(--vt-radius-lg)] bg-[var(--vt-color-surface)] p-5 shadow-[var(--vt-shadow-card)]"
    >
      <h2 class="text-base font-medium">登录</h2>
      <p class="text-sm text-[var(--vt-color-text-secondary)]">
        手机号 + 短信验证码，未注册的手机号将自动创建账号。
      </p>

      <input
        v-model="phone"
        inputmode="numeric"
        maxlength="11"
        placeholder="请输入手机号"
        class="w-full rounded-[var(--vt-radius-md)] border border-[var(--vt-color-border)] px-3 py-2 text-sm outline-none focus:border-[var(--vt-color-primary)]"
      />

      <div class="flex gap-2">
        <input
          v-model="code"
          inputmode="numeric"
          maxlength="6"
          placeholder="6 位验证码"
          class="min-w-0 flex-1 rounded-[var(--vt-radius-md)] border border-[var(--vt-color-border)] px-3 py-2 text-sm outline-none focus:border-[var(--vt-color-primary)]"
        />
        <button
          type="button"
          :disabled="sending"
          class="shrink-0 rounded-[var(--vt-radius-pill)] border border-[var(--vt-color-primary)] px-3 py-2 text-xs font-medium text-[var(--vt-color-primary)] disabled:opacity-60"
          @click="sendCode"
        >
          {{ sending ? "发送中…" : "获取验证码" }}
        </button>
      </div>

      <button
        type="button"
        :disabled="submitting"
        class="w-full rounded-[var(--vt-radius-pill)] bg-[var(--vt-color-primary)] px-6 py-3 text-sm font-medium text-white transition hover:bg-[var(--vt-color-primary-strong)] disabled:opacity-60"
        @click="submit"
      >
        {{ submitting ? "登录中…" : "登录" }}
      </button>

      <p v-if="tip" class="text-xs text-[var(--vt-color-text-secondary)]">{{ tip }}</p>
    </section>
  </main>
</template>
