<script setup>
import { computed, onMounted, ref } from "vue";
import { useRouter } from "vue-router";
import { ApiError, toApiError, unwrap } from "@vt/api-client";
import { interestTagApi, userProfileApi } from "../api/client";

const router = useRouter();
const nickname = ref("");
const bio = ref("");
const avatarUrl = ref("");
const tags = ref([]);
const selected = ref(new Set());
const loading = ref(false);
const saving = ref(false);
const uploading = ref(false);
const tip = ref("");
const fileInput = ref(null);

const selectedCount = computed(() => selected.value.size);
const canSubmit = computed(() => nickname.value.trim().length > 0 && selectedCount.value >= 1);

onMounted(async () => {
  loading.value = true;
  try {
    const [profileBody, tagBody] = await Promise.all([
      userProfileApi.getMyProfile(),
      interestTagApi.listEnabledInterestTags(),
    ]);
    const profile = unwrap(profileBody);
    nickname.value = profile.nickname ?? "";
    bio.value = profile.bio ?? "";
    avatarUrl.value = profile.avatarUrl ?? "";
    selected.value = new Set((profile.interests ?? []).map((tag) => tag.publicId));
    tags.value = unwrap(tagBody);
  } catch (error) {
    showError(error);
  } finally {
    loading.value = false;
  }
});

function toggle(tag) {
  const next = new Set(selected.value);
  if (next.has(tag.publicId)) {
    next.delete(tag.publicId);
  } else if (next.size < 10) {
    next.add(tag.publicId);
  } else {
    tip.value = "最多选择 10 个兴趣";
    return;
  }
  selected.value = next;
}

async function pickAvatar(event) {
  const file = event.target.files?.[0];
  if (!file) {
    return;
  }
  uploading.value = true;
  try {
    const body = await userProfileApi.uploadMyAvatar(file);
    avatarUrl.value = unwrap(body).avatarUrl;
    tip.value = "头像已上传";
  } catch (error) {
    showError(error);
  } finally {
    uploading.value = false;
  }
}

async function submit() {
  if (!canSubmit.value) {
    tip.value = "请填写昵称并至少选择 1 个兴趣";
    return;
  }
  saving.value = true;
  tip.value = "";
  try {
    await userProfileApi.updateMyProfile({ nickname: nickname.value.trim(), bio: bio.value || null });
    await userProfileApi.updateMyInterests({ tagPublicIds: [...selected.value] });
    await router.push("/");
  } catch (error) {
    showError(error);
  } finally {
    saving.value = false;
  }
}

function showError(error) {
  const apiError = toApiError(error);
  tip.value =
    apiError instanceof ApiError ? `${apiError.message}（${apiError.code}）` : "网络异常，请稍后重试";
}
</script>

<template>
  <main class="mx-auto max-w-md space-y-4 px-6 py-6">
    <section
      class="space-y-4 rounded-[var(--vt-radius-lg)] bg-[var(--vt-color-surface)] p-5 shadow-[var(--vt-shadow-card)]"
    >
      <h2 class="text-base font-medium">完善资料</h2>
      <p class="text-sm text-[var(--vt-color-text-secondary)]">
        昵称与兴趣为必填；头像、简介可跳过。头像只保存在站内，不支持外链。
      </p>

      <div class="flex items-center gap-3">
        <img
          v-if="avatarUrl"
          :src="avatarUrl"
          alt="头像"
          class="h-16 w-16 rounded-full object-cover"
        />
        <div v-else class="flex h-16 w-16 items-center justify-center rounded-full bg-[var(--vt-color-bg)] text-xs text-[var(--vt-color-text-secondary)]">
          无头像
        </div>
        <div class="space-y-2">
          <button
            type="button"
            :disabled="uploading"
            class="rounded-[var(--vt-radius-pill)] border border-[var(--vt-color-primary)] px-3 py-1.5 text-xs font-medium text-[var(--vt-color-primary)] disabled:opacity-60"
            @click="fileInput?.click()"
          >
            {{ uploading ? "上传中…" : "上传头像" }}
          </button>
          <p class="text-[11px] text-[var(--vt-color-text-secondary)]">JPEG/PNG，≤2MB</p>
        </div>
        <input ref="fileInput" type="file" accept="image/jpeg,image/png" class="hidden" @change="pickAvatar" />
      </div>

      <input
        v-model="nickname"
        maxlength="20"
        placeholder="昵称（必填，最多 20 字）"
        class="w-full rounded-[var(--vt-radius-md)] border border-[var(--vt-color-border)] px-3 py-2 text-sm outline-none focus:border-[var(--vt-color-primary)]"
      />
      <textarea
        v-model="bio"
        maxlength="200"
        rows="3"
        placeholder="简介（可选，最多 200 字）"
        class="w-full rounded-[var(--vt-radius-md)] border border-[var(--vt-color-border)] px-3 py-2 text-sm outline-none focus:border-[var(--vt-color-primary)]"
      />

      <div>
        <p class="mb-2 text-sm font-medium">兴趣（{{ selectedCount }}/10，至少 1 个）</p>
        <div class="flex flex-wrap gap-2">
          <button
            v-for="tag in tags"
            :key="tag.publicId"
            type="button"
            class="rounded-[var(--vt-radius-pill)] border px-3 py-1.5 text-xs"
            :class="
              selected.has(tag.publicId)
                ? 'border-[var(--vt-color-primary)] bg-[var(--vt-color-primary)] text-white'
                : 'border-[var(--vt-color-border)] text-[var(--vt-color-text-secondary)]'
            "
            @click="toggle(tag)"
          >
            {{ tag.name }}
          </button>
        </div>
      </div>

      <button
        type="button"
        :disabled="saving || loading"
        class="w-full rounded-[var(--vt-radius-pill)] bg-[var(--vt-color-primary)] px-6 py-3 text-sm font-medium text-white transition hover:bg-[var(--vt-color-primary-strong)] disabled:opacity-60"
        @click="submit"
      >
        {{ saving ? "保存中…" : "保存并进入首页" }}
      </button>

      <p v-if="tip" class="text-xs text-[var(--vt-color-text-secondary)]">{{ tip }}</p>
    </section>
  </main>
</template>
