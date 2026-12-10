<script setup>
import { computed, onMounted, reactive, ref } from "vue";
import {
  ElButton,
  ElCard,
  ElDialog,
  ElForm,
  ElFormItem,
  ElInput,
  ElMessage,
  ElSwitch,
  ElTable,
  ElTableColumn,
  ElTag,
} from "element-plus";
import { ApiError, toApiError, unwrap } from "@vt/api-client";
import { adminInterestApi } from "../api/client";

const rows = ref([]);
const loading = ref(false);
const keyword = ref("");
const dialogVisible = ref(false);
const saving = ref(false);
const form = reactive({ publicId: "", code: "", nameZh: "", nameEn: "", enabled: true });
const isEdit = computed(() => Boolean(form.publicId));

onMounted(load);

async function load() {
  loading.value = true;
  try {
    const page = unwrap(
      await adminInterestApi.listInterests({ limit: 50, keyword: keyword.value || undefined }),
    );
    rows.value = page.items ?? [];
  } catch (error) {
    ElMessage.error(messageOf(error));
  } finally {
    loading.value = false;
  }
}

function openCreate() {
  Object.assign(form, { publicId: "", code: "", nameZh: "", nameEn: "", enabled: true });
  dialogVisible.value = true;
}

function openEdit(row) {
  Object.assign(form, {
    publicId: row.publicId,
    code: row.code,
    nameZh: row.name,
    nameEn: row.nameEn,
    enabled: row.enabled,
  });
  dialogVisible.value = true;
}

async function save() {
  saving.value = true;
  try {
    if (isEdit.value) {
      await adminInterestApi.updateInterest(form.publicId, {
        nameZh: form.nameZh,
        nameEn: form.nameEn,
        enabled: form.enabled,
      });
    } else {
      await adminInterestApi.createInterest({
        code: form.code,
        nameZh: form.nameZh,
        nameEn: form.nameEn,
      });
    }
    ElMessage.success("已保存");
    dialogVisible.value = false;
    await load();
  } catch (error) {
    ElMessage.error(messageOf(error));
  } finally {
    saving.value = false;
  }
}

async function toggleEnabled(row) {
  try {
    await adminInterestApi.updateInterest(row.publicId, { enabled: !row.enabled });
    ElMessage.success(row.enabled ? "已停用" : "已启用");
    await load();
  } catch (error) {
    ElMessage.error(messageOf(error));
  }
}

function messageOf(error) {
  const apiError = toApiError(error);
  return apiError instanceof ApiError ? `${apiError.message}（${apiError.code}）` : "请求失败";
}
</script>

<template>
  <div class="interest-page">
    <ElCard shadow="never">
      <template #header>
        <div class="page-head">
          <div class="filters">
            <ElInput v-model="keyword" placeholder="搜索编码 / 中英文名" clearable style="width: 240px" />
            <ElButton @click="load">查询</ElButton>
          </div>
          <ElButton type="primary" @click="openCreate">新增兴趣词</ElButton>
        </div>
      </template>

      <p class="hint">迭代 1 只允许停用，不提供删除；停用后用户端不再展示，但历史选择保留。</p>

      <ElTable v-loading="loading" :data="rows" row-key="publicId" size="small">
        <ElTableColumn prop="code" label="编码" width="140" />
        <ElTableColumn prop="name" label="中文名" width="140" />
        <ElTableColumn prop="nameEn" label="英文名" width="160" />
        <ElTableColumn label="状态" width="90">
          <template #default="{ row }">
            <ElTag :type="row.enabled ? 'success' : 'info'" size="small">
              {{ row.enabled ? "启用" : "停用" }}
            </ElTag>
          </template>
        </ElTableColumn>
        <ElTableColumn label="操作" width="220">
          <template #default="{ row }">
            <ElSwitch
              :model-value="row.enabled"
              inline-prompt
              active-text="启用"
              inactive-text="停用"
              @change="toggleEnabled(row)"
            />
            <ElButton link type="primary" @click="openEdit(row)">编辑</ElButton>
          </template>
        </ElTableColumn>
      </ElTable>
    </ElCard>

    <ElDialog v-model="dialogVisible" :title="isEdit ? '编辑兴趣词' : '新增兴趣词'" width="420px">
      <ElForm label-width="72px">
        <ElFormItem label="编码">
          <ElInput v-model="form.code" :disabled="isEdit" placeholder="唯一编码，如 coffee" />
        </ElFormItem>
        <ElFormItem label="中文名">
          <ElInput v-model="form.nameZh" maxlength="16" placeholder="如 咖啡" />
        </ElFormItem>
        <ElFormItem label="英文名">
          <ElInput v-model="form.nameEn" maxlength="32" placeholder="如 Coffee" />
        </ElFormItem>
        <ElFormItem v-if="isEdit" label="启用">
          <ElSwitch v-model="form.enabled" />
        </ElFormItem>
      </ElForm>
      <template #footer>
        <ElButton @click="dialogVisible = false">取消</ElButton>
        <ElButton type="primary" :loading="saving" @click="save">保存</ElButton>
      </template>
    </ElDialog>
  </div>
</template>

<style scoped>
.interest-page {
  max-width: 980px;
  margin: 0 auto;
  padding: var(--vt-space-6) var(--vt-space-4);
}

.page-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--vt-space-3);
}

.filters {
  display: flex;
  gap: var(--vt-space-2);
}

.hint {
  margin: 0 0 var(--vt-space-3);
  font-size: 12px;
  color: var(--vt-color-text-secondary);
}
</style>
