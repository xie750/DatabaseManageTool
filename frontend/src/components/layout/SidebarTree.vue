<script setup lang="ts">
import { Database, RefreshCw, Table2 } from 'lucide-vue-next';
import type { DatabaseVO } from '../../types/database';
import type { TableVO } from '../../types/table';

defineProps<{
  databases: DatabaseVO[];
  tables: TableVO[];
  currentDatabase: string;
  currentTable: string;
  loading: boolean;
}>();

const emit = defineEmits<{
  refresh: [];
  selectDatabase: [name: string];
  selectTable: [name: string];
}>();
</script>

<template>
  <aside class="sidebar">
    <div class="sidebar-header">
      <strong>数据库</strong>
      <button class="icon-button" title="刷新" :disabled="loading" @click="emit('refresh')">
        <RefreshCw :size="17" />
      </button>
    </div>
    <div class="tree">
      <button
        v-for="database in databases"
        :key="database.name"
        class="tree-item database-node"
        :class="{ active: database.name === currentDatabase && !currentTable }"
        @click="emit('selectDatabase', database.name)"
      >
        <Database :size="16" />
        <span>{{ database.name }}</span>
      </button>
      <div v-if="currentDatabase" class="table-branch">
        <button
          v-for="table in tables"
          :key="table.name"
          class="tree-item table-node"
          :class="{ active: table.name === currentTable }"
          @click="emit('selectTable', table.name)"
        >
          <Table2 :size="15" />
          <span>{{ table.name }}</span>
        </button>
      </div>
      <p v-if="!databases.length" class="empty-text">暂无数据库</p>
    </div>
  </aside>
</template>
