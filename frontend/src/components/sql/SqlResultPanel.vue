<script setup lang="ts">
import type { SqlExecuteResponse, SqlResultColumn, SqlResultRow } from '../../types/sql';

const props = defineProps<{
  result: SqlExecuteResponse | null;
  loading: boolean;
}>();

function displayValue(value: unknown): string {
  if (value == null) return 'NULL';
  if (typeof value === 'object') return JSON.stringify(value);
  return String(value);
}
</script>

<template>
  <div class="sql-result-panel">
    <div v-if="result" class="result-status-bar">
      <div class="status-left">
        <span v-if="result.success" class="ui-badge ui-badge-success">
          ✓ 查询成功
        </span>
        <span v-else class="ui-badge ui-badge-danger">
          ✗ 查询失败
        </span>
        <span class="text-sm text-slate-500">
          影响 {{ result.affectedRows }} 行 · 耗时 {{ result.elapsedMs }}ms
        </span>
      </div>
      <div v-if="result.error" class="text-sm text-red-600">
        {{ result.error }}
      </div>
    </div>

    <div v-if="loading" class="p-8 text-center text-slate-500">
      执行中...
    </div>

    <div v-else-if="!result || !result.columns?.length" class="p-8 text-center text-slate-400">
      执行 SQL 后此处展示结果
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

    <div v-else-if="result.columns?.length" class="p-6 text-center text-slate-400">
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
  padding: 8px 16px;
  border-bottom: 1px solid #f1f5f9;
  background: #f8fafc;
}

.status-left {
  display: flex;
  align-items: center;
  gap: 10px;
}

.result-table-wrap {
  overflow-x: auto;
  max-height: 400px;
  overflow-y: auto;
}
</style>
