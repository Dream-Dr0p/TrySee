<script setup>
import { computed, nextTick, onMounted, onUnmounted, reactive, ref, watch } from "vue";
import { useRouter } from "vue-router";
import { REFRESH_TOKEN_KEYS, TOKEN_KEYS, toApiError, unwrap } from "@vt/api-client";
import { userAuthApi, userFeedApi, userInteractionApi, userProfileApi } from "../api/client";

const router = useRouter();
const scroller = ref(null);
const cards = ref([]);
const nextCursor = ref(null);
const hasMore = ref(false);
const loadingMore = ref(false);
const booting = ref(true);
const refreshing = ref(false);
const error = ref("");
const myPublicId = ref(null);
const activeIndex = ref(0);

const comments = reactive({
  open: false,
  video: null,
  items: [],
  cursor: null,
  hasMore: false,
  text: "",
  loading: false,
  error: "",
});

const REASON_NEW_CREATOR = "新作者扶持";
const LIKE_LABELS = { NONE: "点赞", LOW: "10+", MEDIUM: "100+", HIGH: "1k+" };

let observer = null;

onMounted(async () => {
  await Promise.all([loadProfile(), refreshFeed()]);
  booting.value = false;
});

onUnmounted(stopObserver);

async function loadProfile() {
  try {
    const profile = unwrap(await userProfileApi.getMyProfile());
    myPublicId.value = profile.publicId;
  } catch {
    myPublicId.value = null;
  }
}

/** 无 cursor 即重建快照；4100 表示快照过期，静默重建不弹错。 */
async function refreshFeed() {
  refreshing.value = true;
  error.value = "";
  try {
    const page = unwrap(await userFeedApi.getFeed({ limit: 10 }));
    cards.value = page.items ?? [];
    nextCursor.value = page.nextCursor ?? null;
    hasMore.value = Boolean(page.hasMore);
    activeIndex.value = 0;
    await nextTick();
    if (scroller.value) scroller.value.scrollTop = 0;
    setupObserver();
  } catch (ex) {
    error.value = messageOf(ex);
  } finally {
    refreshing.value = false;
  }
}

async function loadMore() {
  if (loadingMore.value || !hasMore.value || !nextCursor.value) return;
  loadingMore.value = true;
  try {
    const page = unwrap(await userFeedApi.getFeed({ cursor: nextCursor.value, limit: 10 }));
    cards.value = [...cards.value, ...(page.items ?? [])];
    nextCursor.value = page.nextCursor ?? null;
    hasMore.value = Boolean(page.hasMore);
    setupObserver();
  } catch (ex) {
    const apiError = toApiError(ex);
    if (apiError.code === 4100) {
      // 快照过期：静默重建，不弹错误
      await refreshFeed();
    } else {
      error.value = messageOf(ex);
    }
  } finally {
    loadingMore.value = false;
  }
}

function onScroll() {
  const el = scroller.value;
  if (!el) return;
  if (el.scrollTop + el.clientHeight >= el.scrollHeight - el.clientHeight * 0.8) {
    void loadMore();
  }
}

function setupObserver() {
  stopObserver();
  const root = scroller.value;
  if (!root) return;
  observer = new IntersectionObserver(
    (entries) => {
      for (const entry of entries) {
        const video = entry.target.querySelector("video");
        if (!video) continue;
        if (entry.isIntersecting) {
          activeIndex.value = Number(entry.target.dataset.index ?? 0);
          const played = video.play();
          if (played && typeof played.catch === "function") played.catch(() => {});
        } else {
          video.pause();
        }
      }
    },
    { root, threshold: 0.6 },
  );
  root.querySelectorAll("[data-feed-card]").forEach((el) => observer.observe(el));
}

function stopObserver() {
  if (observer) {
    observer.disconnect();
    observer = null;
  }
}

/** 播放在 120 秒后过期：播放器出错时静默换一批。 */
function onVideoError() {
  if (!refreshing.value) void refreshFeed();
}

async function toggleLike(card) {
  try {
    const result = unwrap(
      await (card.liked
        ? userInteractionApi.unlikeVideo(card.videoPublicId)
        : userInteractionApi.likeVideo(card.videoPublicId)),
    );
    card.liked = result.liked;
    card.likeLevel = result.likeLevel;
  } catch (ex) {
    error.value = messageOf(ex);
  }
}

async function notInterested(card) {
  try {
    await userFeedApi.markFeedNotInterested({ videoPublicId: card.videoPublicId });
    cards.value = cards.value.filter((item) => item.videoPublicId !== card.videoPublicId);
    // 服务端已删全部快照，旧游标失效；交给下拉刷新重建
    nextCursor.value = null;
    hasMore.value = false;
    if (comments.open && comments.video?.videoPublicId === card.videoPublicId) closeComments();
    setupObserver();
  } catch (ex) {
    error.value = messageOf(ex);
  }
}

function reasonLabel(card) {
  if (card.reasonKey === "interest") {
    const names = (card.reasonParams ?? [])
      .map((code) => (card.tags ?? []).find((tag) => tag.code === code)?.name ?? code)
      .filter(Boolean);
    return names.length ? `因为你喜欢${names.join("、")}` : "兴趣推荐";
  }
  if (card.reasonKey === "new.creator") return REASON_NEW_CREATOR;
  if (card.reasonKey === "fresh") return "最近发布";
  return "为你探索";
}

async function openComments(card) {
  comments.open = true;
  comments.video = card;
  comments.items = [];
  comments.cursor = null;
  comments.hasMore = false;
  comments.text = "";
  comments.error = "";
  await loadComments(true);
}

function closeComments() {
  comments.open = false;
  comments.video = null;
  comments.items = [];
}

async function loadComments(reset) {
  if (!comments.video) return;
  comments.loading = true;
  comments.error = "";
  try {
    const page = unwrap(
      await userInteractionApi.listVideoComments(comments.video.videoPublicId, {
        limit: 20,
        cursor: reset ? undefined : comments.cursor ?? undefined,
      }),
    );
    comments.items = reset ? page.items ?? [] : [...comments.items, ...(page.items ?? [])];
    comments.cursor = page.nextCursor ?? null;
    comments.hasMore = Boolean(page.hasMore);
  } catch (ex) {
    comments.error = messageOf(ex);
  } finally {
    comments.loading = false;
  }
}

async function submitComment() {
  const content = comments.text.trim();
  if (!content || !comments.video) return;
  try {
    unwrap(await userInteractionApi.createVideoComment(comments.video.videoPublicId, { content }));
    comments.text = "";
    comments.video.commentCount = (comments.video.commentCount ?? 0) + 1;
    await loadComments(true);
  } catch (ex) {
    comments.error = messageOf(ex);
  }
}

async function removeComment(item) {
  try {
    await userInteractionApi.deleteVideoComment(item.publicId);
    if (comments.video) {
      comments.video.commentCount = Math.max(0, (comments.video.commentCount ?? 0) - 1);
    }
    await loadComments(true);
  } catch (ex) {
    comments.error = messageOf(ex);
  }
}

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

const isEmpty = computed(() => !booting.value && !refreshing.value && cards.value.length === 0);

function messageOf(ex) {
  const apiError = toApiError(ex);
  if (apiError.code === 2001 || apiError.code === 2003) {
    void router.push("/login");
  }
  return apiError.message || "操作失败";
}

watch(
  () => comments.open,
  (open) => {
    document.body.style.overflow = open ? "hidden" : "";
  },
);
</script>

<template>
  <main class="relative mx-auto max-w-md px-3 pb-16 pt-2">
    <div class="absolute right-4 top-3 z-20 flex gap-2">
      <button
        type="button"
        class="rounded-[var(--vt-radius-pill)] bg-black/40 px-3 py-1 text-[11px] text-white backdrop-blur"
        :disabled="refreshing"
        @click="refreshFeed"
      >
        {{ refreshing ? "刷新中…" : "刷新" }}
      </button>
      <button
        type="button"
        class="rounded-[var(--vt-radius-pill)] bg-black/40 px-3 py-1 text-[11px] text-white backdrop-blur"
        @click="logout"
      >
        退出
      </button>
    </div>

    <p v-if="error" class="absolute inset-x-4 top-12 z-20 rounded bg-red-500/80 px-3 py-2 text-xs text-white">
      {{ error }}
    </p>

    <div
      ref="scroller"
      class="h-[calc(100vh-9rem)] snap-y snap-mandatory overflow-y-scroll rounded-[var(--vt-radius-lg)] bg-black"
      @scroll.passive="onScroll"
    >
      <p v-if="booting" class="flex h-full items-center justify-center text-sm text-white/70">加载推荐…</p>

      <section
        v-for="(card, index) in cards"
        :key="card.videoPublicId"
        :data-feed-card="true"
        :data-index="index"
        class="relative h-full w-full snap-start overflow-hidden"
      >
        <video
          v-if="card.playUrl"
          :src="card.playUrl"
          :poster="card.coverUrl || undefined"
          class="h-full w-full object-contain"
          muted
          loop
          playsinline
          preload="metadata"
          @error="onVideoError"
        />
        <div v-else class="flex h-full items-center justify-center text-xs text-white/60">暂无播放地址</div>

        <div class="pointer-events-none absolute inset-x-0 bottom-0 bg-gradient-to-t from-black/80 to-transparent p-4 pb-6">
          <p class="text-sm font-medium text-white">{{ card.author?.nickname || "匿名作者" }}</p>
          <p class="mt-1 text-[11px] text-white/70">{{ reasonLabel(card) }}</p>
          <div class="mt-2 flex flex-wrap gap-1">
            <span
              v-for="tag in card.tags"
              :key="tag.publicId"
              class="rounded-[var(--vt-radius-pill)] bg-white/15 px-2 py-0.5 text-[10px] text-white/80"
            >
              {{ tag.name }}
            </span>
          </div>
        </div>

        <div class="absolute bottom-24 right-3 flex flex-col items-center gap-3 text-white">
          <button type="button" class="flex flex-col items-center gap-1" @click="toggleLike(card)">
            <span class="text-xl">{{ card.liked ? "♥" : "♡" }}</span>
            <span class="text-[10px]">{{ LIKE_LABELS[card.likeLevel] ?? "点赞" }}</span>
          </button>
          <button type="button" class="flex flex-col items-center gap-1" @click="openComments(card)">
            <span class="text-xl">💬</span>
            <span class="text-[10px]">{{ card.commentCount ?? 0 }}</span>
          </button>
          <button type="button" class="flex flex-col items-center gap-1" @click="notInterested(card)">
            <span class="text-lg">⊘</span>
            <span class="text-[10px]">不感兴趣</span>
          </button>
        </div>
      </section>

      <p v-if="isEmpty" class="flex h-full flex-col items-center justify-center gap-2 text-sm text-white/70">
        暂时没有可推荐的视频
        <span class="text-[11px] text-white/50">上传并审核通过后就会出现在这里</span>
      </p>

      <p v-if="loadingMore" class="py-4 text-center text-[11px] text-white/60">加载中…</p>
      <p v-else-if="cards.length > 0 && !hasMore" class="py-4 text-center text-[11px] text-white/40">
        已经到底了，刷新换一批
      </p>
    </div>

    <!-- 评论抽屉 -->
    <div v-if="comments.open" class="fixed inset-0 z-30 flex items-end bg-black/50" @click.self="closeComments">
      <div class="max-h-[70vh] w-full space-y-2 rounded-t-[var(--vt-radius-lg)] bg-[var(--vt-color-surface)] p-4">
        <div class="flex items-center justify-between">
          <h2 class="text-sm font-medium">评论 {{ comments.video?.commentCount ?? 0 }}</h2>
          <button type="button" class="text-xs text-[var(--vt-color-text-secondary)]" @click="closeComments">
            关闭
          </button>
        </div>

        <p v-if="comments.error" class="text-xs text-red-500">{{ comments.error }}</p>

        <div class="max-h-[38vh] space-y-3 overflow-y-auto">
          <div v-for="item in comments.items" :key="item.publicId" class="space-y-1">
            <div class="flex items-center justify-between">
              <span class="text-xs font-medium">{{ item.author?.nickname || "用户" }}</span>
              <button
                v-if="item.author?.publicId && item.author.publicId === myPublicId"
                type="button"
                class="text-[10px] text-red-500"
                @click="removeComment(item)"
              >
                删除
              </button>
            </div>
            <p class="text-xs text-[var(--vt-color-text-secondary)]">{{ item.content }}</p>
            <div v-if="item.replies && item.replies.length" class="space-y-1 border-l pl-2">
              <p v-for="reply in item.replies" :key="reply.publicId" class="text-[11px] text-[var(--vt-color-text-secondary)]">
                <span class="font-medium">{{ reply.author?.nickname || "用户" }}：</span>{{ reply.content }}
              </p>
            </div>
            <p v-if="(item.replyCount ?? 0) > (item.replies?.length ?? 0)" class="text-[10px] text-[var(--vt-color-text-disabled)]">
              共 {{ item.replyCount }} 条回复
            </p>
          </div>
          <p v-if="!comments.loading && comments.items.length === 0" class="text-xs text-[var(--vt-color-text-secondary)]">
            还没有评论，说点什么吧。
          </p>
          <button
            v-if="comments.hasMore"
            type="button"
            class="w-full rounded border border-[var(--vt-color-border)] py-1 text-[11px]"
            :disabled="comments.loading"
            @click="loadComments(false)"
          >
            加载更多评论
          </button>
        </div>

        <div class="flex gap-2 pt-1">
          <input
            v-model="comments.text"
            maxlength="500"
            placeholder="友善评论，1–500 字"
            class="min-w-0 flex-1 rounded-[var(--vt-radius-pill)] border border-[var(--vt-color-border)] px-3 py-2 text-xs"
          />
          <button
            type="button"
            class="shrink-0 rounded-[var(--vt-radius-pill)] bg-[var(--vt-color-primary)] px-4 py-2 text-xs text-white"
            @click="submitComment"
          >
            发送
          </button>
        </div>
      </div>
    </div>
  </main>
</template>
