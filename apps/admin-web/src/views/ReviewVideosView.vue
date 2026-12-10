<script setup>
import { onMounted, reactive, ref } from "vue";
import {
  ElButton,
  ElCard,
  ElDialog,
  ElForm,
  ElFormItem,
  ElInput,
  ElMessage,
  ElMessageBox,
  ElOption,
  ElSelect,
  ElTable,
  ElTableColumn,
  ElTag,
} from "element-plus";
import { toApiError, unwrap } from "@vt/api-client";
import { adminVideoApi } from "../api/client";

const REASON_OPTIONS = [
  { value: "CONTENT_VIOLATION", label: "内容违规" },
  { value: "PORNOGRAPHY", label: "色情低俗" },
  { value: "VIOLENCE", label: "暴力血腥" },
  { value: "COPYRIGHT", label: "侵权内容" },
  { value: "OTHER", label: "其他" },
];

const rows = ref([]);
const loading = ref(false);
const nextCursor = ref(null);
const hasMore = ref(false);

const detailVisible = ref(false);
const detail = ref(null);
const detailLoading = ref(false);

const rejectVisible = ref(false);
const rejecting = ref(false);
const rejectForm = reactive({ reasonCode: "CONTENT_VIOLATION", reasonText: "" });

onMounted(load);

async function load(reset = true) {
  loading.value = true;
  try {
    const page = unwrap(
      await adminVideoApi.listReviewVideos({
        limit: 20,
        cursor: reset ? undefined : nextCursor.value ?? undefined,
      }),
    );
    rows.value = reset ? page.items ?? [] : [...rows.value, ...(page.items ?? [])];
    nextCursor.value = page.nextCursor ?? null;
    hasMore.value = Boolean(page.hasMore);
  } catch (error) {
    ElMessage.error(messageOf(error));
  } finally {
    loading.value = false;
  }
}

async function openDetail(row) {
  detailVisible.value = true;
  detailLoading.value = true;
  detail.value = null;
  try {
    detail.value = unwrap(await adminVideoApi.getReviewVideo(row.publicId));
  } catch (error) {
    ElMessage.error(messageOf(error));
  } finally {
    detailLoading.value = false;
  }
}

async function approve() {
  if (!detail.value) {
    return;
  }
  try {
    await ElMessageBox.confirm(
      `确认通过「${detail.value.title}」？通过后公开视频立即进入可见集合。`,
      "二次确认",
      { type: "warning", confirmButtonText: "确认通过", cancelButtonText: "取消" },
    );
  } catch {
    return;
  }
  try {
    unwrap(await adminVideoApi.approveVideo(detail.value.publicId));
    ElMessage.success("已通过");
    detailVisible.value = false;
    await load();
  } catch (error) {
    ElMessage.error(messageOf(error));
  }
}

function openReject() {
  rejectForm.reasonCode = "CONTENT_VIOLATION";
  rejectForm.reasonText = "";
  rejectVisible.value = true;
}

async function submitReject() {
  if (!detail.value) {
    return;
  }
  rejecting.value = true;
  try {
    unwrap(
      await adminVideoApi.rejectVideo(detail.value.publicId, {
        reasonCode: rejectForm.reasonCode,
        reasonText: rejectForm.reasonText || undefined,
      }),
    );
    ElMessage.success("已拒绝");
    rejectVisible.value = false;
    detailVisible.value = false;
    await load();
  } catch (error) {
    ElMessage.error(messageOf(error));
  } finally {
    rejecting.value = false;
  }
}

function formatTime(value) {
  return value ? new Date(value).toLocaleString() : "-";
}

function messageOf(error) {
  return toApiError(error).message || "操作失败";
}
</script>

<template>
  <div class="review">
    <ElCard shadow="never">
      <template #header>
        <div class="review-head">
          <span>视频审核队列</span>
          <ElButton size="small" :loading="loading" @click="load(true)">刷新</ElButton>
        </div>
      </template>

      <ElTable :data="rows" v-loading="loading" size="small" @row-click="openDetail">
        <ElTableColumn label="封面" width="110">
          <template #default="{ row }">
            <img v-if="row.coverUrl" :src="row.coverUrl" alt="cover" class="thumb" />
            <span v-else class="thumb-empty">无</span>
          </template>
        </ElTableColumn>
        <ElTableColumn prop="title" label="标题" min-width="160" />
        <ElTableColumn label="可见性" width="100">
          <template #default="{ row }">
            <ElTag size="small" :type="row.visibility === 'PUBLIC' ? 'success' : 'info'">
              {{ row.visibility === "PUBLIC" ? "公开" : "私密" }}
            </ElTag>
          </template>
        </ElTableColumn>
        <ElTableColumn label="时长" width="90">
          <template #default="{ row }">
            {{ row.durationMs ? (row.durationMs / 1000).toFixed(1) + "s" : "-" }}
          </template>
        </ElTableColumn>
        <ElTableColumn label="提交时间" width="180">
          <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
        </ElTableColumn>
        <ElTableColumn label="操作" width="90">
          <template #default="{ row }">
            <ElButton link type="primary" @click.stop="openDetail(row)">审核</ElButton>
          </template>
        </ElTableColumn>
      </ElTable>

      <p v-if="!loading && rows.length === 0" class="empty">暂无待审视频</p>
      <ElButton v-if="hasMore" class="more" size="small" :loading="loading" @click="load(false)">
        加载更多
      </ElButton>
    </ElCard>

    <ElDialog v-model="detailVisible" title="审核详情" width="620px">
      <div v-if="detailLoading" v-loading="detailLoading" class="detail-loading" />
      <div v-else-if="detail" class="detail">
        <video v-if="detail.playUrl" :src="detail.playUrl" :poster="detail.coverUrl" controls class="player" />
        <p class="detail-title">{{ detail.title }}</p>
        <p class="detail-line">可见性：{{ detail.visibility === "PUBLIC" ? "公开" : "私密" }}</p>
        <p class="detail-line">时长：{{ detail.durationMs ? (detail.durationMs / 1000).toFixed(1) + "s" : "-" }}</p>
        <p class="detail-line">描述：{{ detail.description || "（无）" }}</p>
        <div class="detail-tags">
          <ElTag v-for="tag in detail.tags" :key="tag.publicId" size="small">{{ tag.name }}</ElTag>
        </div>
        <div class="detail-actions">
          <ElButton type="success" @click="approve">通过</ElButton>
          <ElButton type="danger" @click="openReject">拒绝</ElButton>
        </div>
      </div>
    </ElDialog>

    <ElDialog v-model="rejectVisible" title="拒绝视频" width="420px">
      <ElForm label-width="80px">
        <ElFormItem label="原因">
          <ElSelect v-model="rejectForm.reasonCode" class="full">
            <ElOption v-for="option in REASON_OPTIONS" :key="option.value" :label="option.label" :value="option.value" />
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="说明">
          <ElInput v-model="rejectForm.reasonText" type="textarea" maxlength="200" show-word-limit :rows="3" />
        </ElFormItem>
      </ElForm>
      <template #footer>
        <ElButton @click="rejectVisible = false">取消</ElButton>
        <ElButton type="danger" :loading="rejecting" @click="submitReject">确认拒绝</ElButton>
      </template>
    </ElDialog>
  </div>
</template>

<style scoped>
.review {
  max-width: 960px;
  margin: 0 auto;
  padding: var(--vt-space-6) var(--vt-space-4);
}

.review-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.thumb {
  width: 84px;
  height: 48px;
  object-fit: cover;
  border-radius: 4px;
}

.thumb-empty {
  color: var(--vt-color-text-disabled);
  font-size: 12px;
}

.empty {
  margin: var(--vt-space-4) 0 0;
  text-align: center;
  font-size: 13px;
  color: var(--vt-color-text-secondary);
}

.more {
  margin-top: var(--vt-space-3);
}

.detail {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.player {
  width: 100%;
  max-height: 320px;
  background: #000;
  border-radius: 6px;
}

.detail-title {
  margin: 0;
  font-size: 15px;
  font-weight: 600;
}

.detail-line {
  margin: 0;
  font-size: 13px;
  color: var(--vt-color-text-secondary);
  word-break: break-all;
}

.detail-tags {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
}

.detail-actions {
  display: flex;
  gap: 8px;
  margin-top: 4px;
}

.detail-loading {
  height: 160px;
}

.full {
  width: 100%;
}
</style>
