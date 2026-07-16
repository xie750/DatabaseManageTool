<script setup lang="ts">
import { computed } from 'vue';
import type { Component } from 'vue';
import { ChevronRight } from 'lucide-vue-next';
import { folderState } from '../../stores/schemaStore';

type ObjectFolder = 'tables' | 'views' | 'functions' | 'queries';

const props = defineProps<{
  dbName: string;
  folder: ObjectFolder;
  icon: Component;
  label: string;
  count: number;
  items: Record<string, unknown>[];
  itemKey: string;
  itemLabelKey?: string;
  selectable?: boolean;
  active?: boolean;
}>();

const emit = defineEmits<{
  open: [folder: ObjectFolder];
  select: [name: string, item: Record<string, unknown>];
}>();

const isOpen = computed({
  get: () => folderState[props.dbName]?.[props.folder] ?? false,
  set: (val: boolean) => {
    if (!folderState[props.dbName]) {
      folderState[props.dbName] = {
        tables: false, views: false, functions: false, queries: false
      };
    }
    folderState[props.dbName][props.folder] = val;
  }
});

function toggle() {
  isOpen.value = !isOpen.value;
  emit('open', props.folder);
}

function handleSelect(item: Record<string, unknown>) {
  emit('select', String(item[props.itemKey]), item);
}
</script>

<template>
  <div class="mb-0.5">
    <button
      class="flex min-h-8 w-full items-center gap-1.5 rounded-md px-2 text-left text-xs font-semibold text-slate-500 hover:bg-slate-100 transition-colors"
      :class="{ 'bg-teal-50 text-teal-800': active }"
      type="button"
      @click="toggle"
    >
      <component
        :is="icon"
        :size="13"
        class="shrink-0 text-slate-400"
      />
      <span class="flex-1 truncate">{{ label }}</span>
      <span class="text-[11px] text-slate-400">{{ count }}</span>
      <ChevronRight
        :size="12"
        class="shrink-0 transition-transform text-slate-400"
        :class="{ 'rotate-90': isOpen }"
      />
    </button>

    <div v-if="isOpen" class="ml-4 mt-0.5 grid gap-0.5">
      <button
        v-for="item in items"
        :key="String(item[itemKey])"
        class="flex min-h-8 w-full items-center gap-2 rounded-md px-2 text-left text-sm text-slate-600 hover:bg-slate-100 truncate"
        type="button"
        @click="handleSelect(item)"
      >
        <span class="truncate">{{ String(item[itemLabelKey || itemKey]) }}</span>
      </button>
      <p v-if="!items.length" class="px-2 py-2 text-xs text-slate-400">暂无数据</p>
    </div>
  </div>
</template>
