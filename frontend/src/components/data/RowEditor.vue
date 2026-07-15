<script setup lang="ts">
import { reactive, watch } from 'vue';
import type { ColumnVO } from '../../types/table';
import type { RowData } from '../../types/data';

const props = defineProps<{
  open: boolean;
  mode: 'create' | 'edit';
  columns: ColumnVO[];
  row?: RowData | null;
}>();

const emit = defineEmits<{
  close: [];
  submit: [row: RowData];
}>();

const form = reactive<RowData>({});

watch(() => props.open, (open) => {
  if (open) {
    Object.keys(form).forEach((key) => delete form[key]);
    for (const column of props.columns) {
      if (props.mode === 'create' && column.autoIncrement) {
        continue;
      }
      form[column.name] = props.row?.[column.name] ?? '';
    }
  }
});
</script>

<template>
  <div v-if="open" class="modal-backdrop">
    <form class="modal" @submit.prevent="emit('submit', { ...form })">
      <h2>{{ mode === 'create' ? '新增行数据' : '修改行数据' }}</h2>
      <label v-for="column in columns" :key="column.name" v-show="!(mode === 'create' && column.autoIncrement)">
        {{ column.name }}
        <input v-model="form[column.name]" :disabled="mode === 'edit' && column.primaryKey" />
      </label>
      <div class="modal-actions">
        <button type="button" @click="emit('close')">取消</button>
        <button class="primary" type="submit">保存</button>
      </div>
    </form>
  </div>
</template>
