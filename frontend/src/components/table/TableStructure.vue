<script setup lang="ts">
import type { TableDetailVO } from '../../types/table';

defineProps<{
  detail: TableDetailVO | null;
}>();
</script>

<template>
  <section class="panel">
    <header class="panel-header">
      <h2>表结构</h2>
      <span v-if="detail">{{ detail.tableName }}</span>
    </header>
    <div v-if="detail" class="structure-table">
      <div class="grid-head">字段名</div>
      <div class="grid-head">类型</div>
      <div class="grid-head">约束</div>
      <div class="grid-head">默认值</div>
      <div class="grid-head">备注</div>
      <template v-for="column in detail.columns" :key="column.name">
        <div>{{ column.name }}</div>
        <div>{{ column.columnType }}</div>
        <div class="tags">
          <span v-if="column.primaryKey">主键</span>
          <span v-if="column.autoIncrement">自增</span>
          <span v-if="!column.nullable">非空</span>
        </div>
        <div>{{ column.defaultValue ?? '-' }}</div>
        <div>{{ column.comment || '-' }}</div>
      </template>
    </div>
    <p v-else class="empty-text">请选择数据表</p>
  </section>
</template>
