<script setup>
import { computed, onMounted, ref } from "vue";
import { useRouter } from "vue-router";
import { toApiError, unwrap } from "@vt/api-client";
import { interestTagApi, userVideoApi } from "../api/client";

const router = useRouter();
const tags = ref([]);
const title = ref("");
const description = ref("");
const visibility = ref("PUBLIC");
const selected = ref(new Set());
const videoFile = ref(null);
const coverFile = ref(null);
const busy = ref(false);
const progress = ref(0);
const phase = ref("");
const error = ref("");

const selectedTags = computed(() => Array.from(selected.value));
const canSubmit = computed(
  () => title.value.trim().length > 0 && selectedTags.value.length >= 1 && Boolean(videoFile.value),
);

onMounted(async () => {
  try {
    tags.value = unwrap(await interestTagApi.listEnabledInterestTags());
  } catch (ex) {
    error.value = messageOf(ex);
  }
});

function toggle(tag) {
  const next = new Set(selected.value);
  if (next.has(tag.publicId)) {
    next.delete(tag.publicId);
  } else if (next.size < 5) {
    next.add(tag.publicId);
  } else {
    error.value = "视频标签最多 5 个";
    return;
  }
  selected.value = next;
}

function pickVideo(event) {
  videoFile.value = event.target.files?.[0] ?? null;
}

function pickCover(event) {
  coverFile.value = event.target.files?.[0] ?? null;
}

async function submit() {
  if (!canSubmit.value || busy.value) {
    return;
  }
  busy.value = true;
  error.value = "";
  progress.value = 0;
  try {
    phase.value = "创建视频";
    const created = unwrap(
      await userVideoApi.createVideo({
        title: title.value.trim(),
        description: description.value.trim() || undefined,
        visibility: visibility.value,
        tagPublicIds: selectedTags.value,
      }),
    );

    if (coverFile.value) {
      phase.value = "上传封面";
      const coverTicket = unwrap(
        await userVideoApi.createVideoUploadUrl(created.publicId, {
          kind: "COVER",
          size: coverFile.value.size,
          contentType: coverFile.value.type,
        }),
      );
      await postToStorage(coverTicket, coverFile.value);
    }

    phase.value = "上传视频";
    const ticket = unwrap(
      await userVideoApi.createVideoUploadUrl(created.publicId, {
        kind: "VIDEO",
        size: videoFile.value.size,
        contentType: videoFile.value.type,
      }),
    );
    await postToStorage(ticket, videoFile.value, (percent) => {
      progress.value = percent;
    });

    phase.value = "提交转码";
    unwrap(await userVideoApi.completeVideoUpload(created.publicId));
    await router.push("/my-videos");
  } catch (ex) {
    error.value = messageOf(ex);
    phase.value = "";
  } finally {
    busy.value = false;
  }
}

/** 直传 MinIO：字段在前、file 必须最后追加；XHR 才能拿到上传进度。 */
function postToStorage(ticket, file, onProgress) {
  return new Promise((resolve, reject) => {
    const form = new FormData();
    Object.entries(ticket.fields ?? {}).forEach(([key, value]) => form.append(key, value));
    form.append("file", file);

    const xhr = new XMLHttpRequest();
    xhr.open("POST", ticket.url);
    xhr.upload.onprogress = (event) => {
      if (onProgress && event.lengthComputable) {
        onProgress(Math.round((event.loaded / event.total) * 100));
      }
    };
    xhr.onload = () => {
      if (xhr.status >= 200 && xhr.status < 300) {
        resolve();
      } else {
        reject(new Error(`直传失败（HTTP ${xhr.status}）`));
      }
    };
    xhr.onerror = () => reject(new Error("直传网络异常"));
    xhr.send(form);
  });
}

function messageOf(error) {
  const apiError = toApiError(error);
  return apiError.message || "操作失败";
}
</script>

<template>
  <main class="mx-auto max-w-md space-y-4 px-6 py-6">
    <section class="space-y-3 rounded-[var(--vt-radius-lg)] bg-[var(--vt-color-surface)] p-5 shadow-[var(--vt-shadow-card)]">
      <h1 class="text-base font-medium">上传视频</h1>

      <label class="block text-xs text-[var(--vt-color-text-secondary)]">
        标题
        <input v-model="title" maxlength="60" class="mt-1 w-full rounded border border-[var(--vt-color-border)] px-3 py-2 text-sm" />
      </label>

      <label class="block text-xs text-[var(--vt-color-text-secondary)]">
        描述（可选）
        <textarea v-model="description" maxlength="500" rows="3" class="mt-1 w-full rounded border border-[var(--vt-color-border)] px-3 py-2 text-sm" />
      </label>

      <div class="text-xs text-[var(--vt-color-text-secondary)]">
        可见性
        <div class="mt-1 flex gap-2">
          <button
            type="button"
            class="rounded border px-3 py-1 text-sm"
            :class="visibility === 'PUBLIC' ? 'border-[var(--vt-color-primary)] text-[var(--vt-color-primary)]' : 'border-[var(--vt-color-border)]'"
            @click="visibility = 'PUBLIC'"
          >
            公开
          </button>
          <button
            type="button"
            class="rounded border px-3 py-1 text-sm"
            :class="visibility === 'PRIVATE' ? 'border-[var(--vt-color-primary)] text-[var(--vt-color-primary)]' : 'border-[var(--vt-color-border)]'"
            @click="visibility = 'PRIVATE'"
          >
            私密
          </button>
        </div>
      </div>

      <div class="text-xs text-[var(--vt-color-text-secondary)]">
        视频标签（1–5 个）
        <div class="mt-1 flex flex-wrap gap-2">
          <button
            v-for="tag in tags"
            :key="tag.publicId"
            type="button"
            class="rounded-full border px-3 py-1 text-xs"
            :class="selected.has(tag.publicId) ? 'border-[var(--vt-color-primary)] text-[var(--vt-color-primary)]' : 'border-[var(--vt-color-border)]'"
            @click="toggle(tag)"
          >
            {{ tag.name }}
          </button>
        </div>
      </div>

      <label class="block text-xs text-[var(--vt-color-text-secondary)]">
        视频文件（MP4/MOV/WebM，≤500MB）
        <input type="file" accept="video/mp4,video/quicktime,video/webm" class="mt-1 block w-full text-xs" @change="pickVideo" />
      </label>

      <label class="block text-xs text-[var(--vt-color-text-secondary)]">
        封面（可选，不传则转码时抽帧）
        <input type="file" accept="image/jpeg,image/png" class="mt-1 block w-full text-xs" @change="pickCover" />
      </label>

      <p v-if="error" class="text-xs text-red-500">{{ error }}</p>
      <div v-if="busy" class="space-y-1">
        <p class="text-xs text-[var(--vt-color-text-secondary)]">{{ phase }} · {{ progress }}%</p>
        <div class="h-1 w-full rounded bg-[var(--vt-color-bg)]">
          <div class="h-1 rounded bg-[var(--vt-color-primary)]" :style="{ width: progress + '%' }" />
        </div>
      </div>

      <button
        type="button"
        class="w-full rounded-[var(--vt-radius-md)] bg-[var(--vt-color-primary)] py-2 text-sm text-white disabled:opacity-50"
        :disabled="!canSubmit || busy"
        @click="submit"
      >
        上传并提交审核
      </button>
    </section>
  </main>
</template>
