<script setup lang="ts">
import type { TableVO } from '../../types/table';

defineProps<{
  tables: TableVO[];
  currentTable: string;
}>();

const emit = defineEmits<{
  select: [name: string];
}>();
</script>

<template>
  <div class="table-list">
    <button
      v-for="table in tables"
      :key="table.name"
      class="table-row"
      :class="{ active: table.name === currentTable }"
      @click="emit('select', table.name)"
    >
      <span class="strong">{{ table.name }}</span>
      <span>{{ table.comment || '无备注' }}</span>
      <span>{{ table.rowsCount ?? 0 }} 行</span>
      <span>{{ table.updateTime || '-' }}</span>
    </button>
    <p v-if="!tables.length" class="empty-text">当前数据库暂无数据表</p>
  </div>
</template>
