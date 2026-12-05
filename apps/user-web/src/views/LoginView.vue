<script setup lang="ts">
import { ref } from "vue";
import { ApiError, SmsCodeRequestSceneEnum, unwrap } from "@vt/api-client";
import { userSmsApi } from "../api/client";

const phone = ref("13800138000");
const sending = ref(false);
const tip = ref("");

async function sendCode() {
  sending.value = true;
  tip.value = "";
  try {
    const response = await userSmsApi.sendSmsCode({
      smsCodeRequest: { phone: phone.value, scene: SmsCodeRequestSceneEnum.Login },
    });
    unwrap(response.data);
    tip.value = "验证码已发送（开发环境固定 123456，5 分钟内有效）";
  } catch (error) {
    tip.value =
      error instanceof ApiError ? `${error.message}（${error.code}）` : "网络异常，请稍后重试";
  } finally {
    sending.value = false;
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
        手机号 + 短信验证码。登录接口在迭代 1 开放，本页先打通「发码」链路。
      </p>

      <input
        v-model="phone"
        inputmode="numeric"
        maxlength="11"
        placeholder="请输入手机号"
        class="w-full rounded-[var(--vt-radius-md)] border border-[var(--vt-color-border)] px-3 py-2 text-sm outline-none focus:border-[var(--vt-color-primary)]"
      />

      <button
        type="button"
        :disabled="sending"
        class="w-full rounded-[var(--vt-radius-pill)] bg-[var(--vt-color-primary)] px-6 py-3 text-sm font-medium text-white transition hover:bg-[var(--vt-color-primary-strong)] disabled:opacity-60"
        @click="sendCode"
      >
        {{ sending ? "发送中…" : "获取验证码" }}
      </button>

      <p v-if="tip" class="text-xs text-[var(--vt-color-text-secondary)]">{{ tip }}</p>
    </section>
  </main>
</template>
