<script setup>
import { computed, onMounted, onUnmounted, ref } from "vue";
import { useRouter } from "vue-router";
import { toApiError, unwrap } from "@vt/api-client";
import { userVideoApi } from "../api/client";

const router = useRouter();
const items = ref([]);
const nextCursor = ref(null);
const hasMore = ref(false);
const loading = ref(false);
const error = ref("");
const playing = ref(null);
const polling = ref(false);

const STATUS_LABELS = {
  UPLOADING: "待上传",
  TRANSCODING: "转码中",
  PENDING_REVIEW: "审核中",
  PUBLISHED: "已发布",
  APPROVED: "已通过（私密）",
  REJECTED: "已拒绝",
  OFFLINE: "已下架",
  TRANSCODE_FAILED: "转码失败（将重试）",
  FAILED_PERMANENT: "转码失败",
  DELETED: "已删除",
};

let timer = null;
let pollRounds = 0;

const hasTranscoding = computed(() => items.value.some((item) => item.status === "TRANSCODING"));

onMounted(async () => {
  await load();
  startPolling();
});

onUnmounted(stopPolling);

async function load(reset = true) {
  loading.value = true;
  error.value = "";
  try {
    const page = unwrap(
      await userVideoApi.listMyVideos({ limit: 20, cursor: reset ? undefined : nextCursor.value ?? undefined }),
    );
    items.value = reset ? page.items ?? [] : [...items.value, ...(page.items ?? [])];
    nextCursor.value = page.nextCursor ?? null;
    hasMore.value = Boolean(page.hasMore);
  } catch (ex) {
    error.value = messageOf(ex);
  } finally {
    loading.value = false;
  }
}

function startPolling() {
  stopPolling();
  timer = setInterval(async () => {
    if (pollRounds >= 24 || !hasTranscoding.value) {
      return;
    }
    pollRounds += 1;
    polling.value = true;
    try {
      await load();
    } finally {
      polling.value = false;
    }
  }, 5000);
}

function stopPolling() {
  if (timer) {
    clearInterval(timer);
    timer = null;
  }
}

async function play(item) {
  try {
    const info = unwrap(await userVideoApi.getMyVideoPlayInfo(item.publicId));
    playing.value = { url: info.playUrl, poster: info.coverUrl, title: item.title };
  } catch (ex) {
    error.value = messageOf(ex);
  }
}

async function remove(item) {
  if (!window.confirm(`确认删除「${item.title}」？删除后不可播放。`)) {
    return;
  }
  try {
    await userVideoApi.deleteMyVideo(item.publicId);
    await load();
  } catch (ex) {
    error.value = messageOf(ex);
  }
}

function statusClass(status) {
  if (status === "PUBLISHED" || status === "APPROVED") {
    return "text-emerald-600";
  }
  if (status === "REJECTED" || status === "FAILED_PERMANENT" || status === "OFFLINE") {
    return "text-red-500";
  }
  return "text-[var(--vt-color-text-secondary)]";
}

function messageOf(error) {
  const apiError = toApiError(error);
  if (apiError.code === 2001 || apiError.code === 2003) {
    void router.push("/login");
  }
  return apiError.message || "操作失败";
}
</script>

<template>
  <main class="mx-auto max-w-md space-y-4 px-6 py-6">
    <div class="flex items-center justify-between">
      <h1 class="text-base font-medium">我的视频</h1>
      <button type="button" class="text-xs text-[var(--vt-color-primary)]" @click="router.push('/upload')">
        + 上传视频
      </button>
    </div>

    <p v-if="error" class="text-xs text-red-500">{{ error }}</p>
    <p v-if="polling" class="text-xs text-[var(--vt-color-text-disabled)]">转码中，自动刷新…</p>

    <section
      v-for="item in items"
      :key="item.publicId"
      class="flex gap-3 rounded-[var(--vt-radius-lg)] bg-[var(--vt-color-surface)] p-3 shadow-[var(--vt-shadow-card)]"
    >
      <div class="h-20 w-28 shrink-0 overflow-hidden rounded bg-[var(--vt-color-bg)]">
        <img v-if="item.coverUrl" :src="item.coverUrl" alt="封面" class="h-full w-full object-cover" />
      </div>
      <div class="flex min-w-0 flex-1 flex-col justify-between">
        <div>
          <p class="truncate text-sm font-medium">{{ item.title }}</p>
          <p class="text-xs" :class="statusClass(item.status)">
            {{ STATUS_LABELS[item.status] ?? item.status }}
            <span v-if="item.visibility === 'PRIVATE'">· 私密</span>
          </p>
          <p v-if="item.rejectReason?.text || item.rejectReason?.code" class="text-xs text-red-500">
            原因：{{ item.rejectReason.text || item.rejectReason.code }}
          </p>
        </div>
        <div class="flex gap-3 text-xs">
          <button
            type="button"
            class="text-[var(--vt-color-primary)] disabled:opacity-40"
            :disabled="item.status !== 'PUBLISHED' && item.status !== 'APPROVED'"
            @click="play(item)"
          >
            播放
          </button>
          <button type="button" class="text-red-500" @click="remove(item)">删除</button>
        </div>
      </div>
    </section>

    <p v-if="!loading && items.length === 0" class="text-xs text-[var(--vt-color-text-secondary)]">
      还没有视频，先上传一个吧。
    </p>

    <button
      v-if="hasMore"
      type="button"
      class="w-full rounded border border-[var(--vt-color-border)] py-2 text-xs"
      :disabled="loading"
      @click="load(false)"
    >
      加载更多
    </button>

    <div v-if="playing" class="fixed inset-0 z-10 flex items-center justify-center bg-black/60 p-4" @click.self="playing = null">
      <div class="w-full max-w-lg space-y-2 rounded bg-black p-3">
        <video :src="playing.url" :poster="playing.poster" controls autoplay class="w-full" />
        <div class="flex justify-between text-xs text-white">
          <span class="truncate">{{ playing.title }}</span>
          <button type="button" @click="playing = null">关闭</button>
        </div>
      </div>
    </div>
  </main>
</template>
