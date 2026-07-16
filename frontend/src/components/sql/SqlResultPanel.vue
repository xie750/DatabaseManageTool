<script setup lang="ts">
import type { SqlExecuteResponse } from '../../types/sql';

defineProps<{
  result: SqlExecuteResponse | null;
  loading: boolean;
}>();

function displayValue(value: unknown): string {
  if (value == null) return 'NULL';
  if (typeof value === 'object') return JSON.stringify(value);
  return String(value);
}

function rowSummary(result: SqlExecuteResponse) {
  if (result.columns?.length) {
    return `返回 ${result.rows?.length || 0} / ${result.totalRows || result.rows?.length || 0} 行`;
  }
  return `影响 ${result.affectedRows || 0} 行`;
}
</script>

<template>
  <div class="sql-result-panel">
    <div v-if="result" class="result-status-bar">
      <div class="status-left">
        <span v-if="result.success" class="ui-badge ui-badge-success">
          执行成功
        </span>
        <span v-else class="ui-badge ui-badge-danger">
          执行失败
        </span>
        <span class="text-sm text-slate-500">
          {{ rowSummary(result) }} · 耗时 {{ result.elapsedMs }}ms
        </span>
      </div>
      <div v-if="result.error" class="result-message" :class="result.success ? 'text-amber-600' : 'text-red-600'">
        {{ result.error }}
      </div>
    </div>

    <div v-if="loading" class="p-8 text-center text-slate-500">
      正在执行 SQL...
    </div>

    <div v-else-if="result && !result.success" class="result-error">
      <div class="font-semibold text-red-700">SQL 执行没有成功</div>
      <div class="mt-2 whitespace-pre-wrap text-sm text-red-600">
        {{ result.error || '后端未返回具体错误信息' }}
      </div>
    </div>

    <div v-else-if="!result" class="p-8 text-center text-slate-400">
      执行 SQL 后此处展示结果
    </div>

    <div v-else-if="!result.columns?.length" class="p-8 text-center text-slate-400">
      执行成功，没有返回结果集
    </div>

    <div v-else-if="result.rows?.length" class="result-table-wrap">
      <table class="ui-table">
        <thead>
          <tr>
            <th v-for="col in result.columns" :key="col.name">
              {{ col.name }}
              <span class="text-xs text-slate-400">{{ col.type }}</span>
            </th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="(row, idx) in result.rows" :key="idx">
            <td v-for="col in result.columns" :key="col.name" class="truncate-cell">
              {{ displayValue(row.values[col.name]) }}
            </td>
          </tr>
        </tbody>
      </table>
    </div>

    <div v-else class="p-6 text-center text-slate-400">
      查询返回 0 行
    </div>
  </div>
</template>

<style scoped>
.sql-result-panel {
  border-top: 1px solid #e2e8f0;
  background: #fff;
}

.result-status-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 8px 16px;
  border-bottom: 1px solid #f1f5f9;
  background: #f8fafc;
}

.status-left {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.result-message {
  max-width: 55%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 13px;
}

.result-table-wrap {
  overflow-x: auto;
  max-height: 400px;
  overflow-y: auto;
}

.result-error {
  margin: 12px 16px 16px;
  border: 1px solid #fecaca;
  border-radius: 6px;
  background: #fef2f2;
  padding: 12px 14px;
}
</style>
