<script setup lang="ts">
import { Edit3, Plus, RefreshCw, Trash2 } from 'lucide-vue-next';
import type { PageResult } from '../../types/common';
import type { RowData } from '../../types/data';
import type { ColumnVO } from '../../types/table';
import PaginationBar from './PaginationBar.vue';

const props = defineProps<{
  columns: ColumnVO[];
  rows: PageResult<RowData>;
  loading: boolean;
}>();

const emit = defineEmits<{
  refresh: [];
  create: [];
  edit: [row: RowData];
  delete: [row: RowData];
  page: [page: number];
}>();

function primaryKey() {
  return props.columns.find((column) => column.primaryKey)?.name || '';
}
</script>

<template>
  <section class="panel">
    <header class="panel-header">
      <h2>表数据</h2>
      <div class="toolbar compact">
        <button @click="emit('refresh')" :disabled="loading">
          <RefreshCw :size="16" />
          刷新
        </button>
        <button class="primary" :disabled="!columns.length" @click="emit('create')">
          <Plus :size="16" />
          新增
        </button>
      </div>
    </header>
    <div v-if="columns.length" class="data-table-wrap">
      <table class="data-table">
        <thead>
          <tr>
            <th v-for="column in columns" :key="column.name">{{ column.name }}</th>
            <th class="action-col">操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="(row, index) in rows.records" :key="index">
            <td v-for="column in columns" :key="column.name">{{ row[column.name] ?? '' }}</td>
            <td class="row-actions">
              <button class="icon-button" title="编辑" :disabled="!primaryKey()" @click="emit('edit', row)">
                <Edit3 :size="16" />
              </button>
              <button class="icon-button danger" title="删除" :disabled="!primaryKey()" @click="emit('delete', row)">
                <Trash2 :size="16" />
              </button>
            </td>
          </tr>
        </tbody>
      </table>
      <p v-if="!rows.records.length" class="empty-text">暂无数据</p>
    </div>
    <p v-else class="empty-text">请选择数据表</p>
    <PaginationBar :page="rows.page" :page-size="rows.pageSize" :total="rows.total" @change="emit('page', $event)" />
  </section>
</template>
