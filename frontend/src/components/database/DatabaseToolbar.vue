<script setup lang="ts">
import { Edit3, Plus, Trash2 } from 'lucide-vue-next';

defineProps<{
  currentDatabase: string;
}>();

const emit = defineEmits<{
  create: [];
  edit: [];
  drop: [];
}>();
</script>

<template>
  <div class="toolbar">
    <button class="primary" @click="emit('create')">
      <Plus :size="16" />
      新建数据库
    </button>
    <button :disabled="!currentDatabase" @click="emit('edit')">
      <Edit3 :size="16" />
      修改配置
    </button>
    <button class="danger" :disabled="!currentDatabase" @click="emit('drop')">
      <Trash2 :size="16" />
      删除数据库
    </button>
  </div>
</template>
