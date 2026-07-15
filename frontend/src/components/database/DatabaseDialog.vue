<script setup lang="ts">
import { reactive, watch } from 'vue';

const props = defineProps<{
  open: boolean;
  mode: 'create' | 'edit';
  databaseName?: string;
}>();

const emit = defineEmits<{
  close: [];
  submit: [payload: { databaseName: string; charset: string; collation: string }];
}>();

const form = reactive({
  databaseName: '',
  charset: 'utf8mb4',
  collation: 'utf8mb4_general_ci'
});

watch(() => props.open, (open) => {
  if (open) {
    form.databaseName = props.databaseName || '';
    form.charset = 'utf8mb4';
    form.collation = 'utf8mb4_general_ci';
  }
});
</script>

<template>
  <div v-if="open" class="modal-backdrop">
    <form class="modal" @submit.prevent="emit('submit', { ...form })">
      <h2>{{ mode === 'create' ? '新建数据库' : '修改数据库配置' }}</h2>
      <label>
        数据库名
        <input v-model.trim="form.databaseName" :disabled="mode === 'edit'" required />
      </label>
      <label>
        字符集
        <select v-model="form.charset">
          <option value="utf8mb4">utf8mb4</option>
          <option value="utf8">utf8</option>
        </select>
      </label>
      <label>
        排序规则
        <select v-model="form.collation">
          <option v-if="form.charset === 'utf8mb4'" value="utf8mb4_general_ci">utf8mb4_general_ci</option>
          <option v-if="form.charset === 'utf8mb4'" value="utf8mb4_unicode_ci">utf8mb4_unicode_ci</option>
          <option v-if="form.charset === 'utf8mb4'" value="utf8mb4_0900_ai_ci">utf8mb4_0900_ai_ci</option>
          <option v-if="form.charset === 'utf8'" value="utf8_general_ci">utf8_general_ci</option>
          <option v-if="form.charset === 'utf8'" value="utf8_unicode_ci">utf8_unicode_ci</option>
        </select>
      </label>
      <div class="modal-actions">
        <button type="button" @click="emit('close')">取消</button>
        <button class="primary" type="submit">保存</button>
      </div>
    </form>
  </div>
</template>
