<script setup lang="ts">
import { ChevronLeft, ChevronRight } from 'lucide-vue-next';

defineProps<{
  page: number;
  pageSize: number;
  total: number;
}>();

const emit = defineEmits<{
  change: [page: number];
}>();
</script>

<template>
  <div class="pagination">
    <span>共 {{ total }} 条</span>
    <button class="icon-button" title="上一页" :disabled="page <= 1" @click="emit('change', page - 1)">
      <ChevronLeft :size="17" />
    </button>
    <span>第 {{ page }} 页</span>
    <button class="icon-button" title="下一页" :disabled="page * pageSize >= total" @click="emit('change', page + 1)">
      <ChevronRight :size="17" />
    </button>
  </div>
</template>
