<script setup lang="ts">
import { onMounted, ref, watch } from 'vue';
import { Clock, Play, Trash2, X } from 'lucide-vue-next';
import type { SqlHistoryVO } from '../../types/sql';
import { getSqlHistory, clearSqlHistory } from '../../api/sql';

const props = defineProps<{
  connectionId: string;
}>();

const emit = defineEmits<{
  'loadSql': [sql: string];
  'close': [];
}>();

const history = ref<SqlHistoryVO[]>([]);
const loading = ref(false);

async function load() {
  if (!props.connectionId) {
    history.value = [];
    loading.value = false;
    return;
  }
  loading.value = true;
  try {
    history.value = await getSqlHistory(props.connectionId);
  } finally {
    loading.value = false;
  }
}

async function clearAll() {
  if (!props.connectionId) return;
  await clearSqlHistory(props.connectionId);
  history.value = [];
}

function useSql(item: SqlHistoryVO) {
  emit('loadSql', item.sql);
}

function formatTime(iso: string): string {
  const date = new Date(iso);
  const now = new Date();
  const diff = now.getTime() - date.getTime();
  if (diff < 60000) return '刚刚';
  if (diff < 3600000) return Math.floor(diff / 60000) + ' 分钟前';
  if (diff < 86400000) return Math.floor(diff / 3600000) + ' 小时前';
  return date.toLocaleDateString('zh-CN') + ' ' + date.toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' });
}

onMounted(load);
watch(() => props.connectionId, load);
</script>

<template>
  <div class="sql-history-panel">
    <div class="panel-header">
      <h3 class="panel-title">
        <Clock :size="16" />
        查询历史
      </h3>
      <div class="panel-actions">
        <button class="ui-button ui-button-ghost" type="button" @click="clearAll" :disabled="!history.length">
          <Trash2 :size="14" />
        </button>
        <button class="ui-button ui-button-ghost" type="button" @click="emit('close')">
          <X :size="14" />
        </button>
      </div>
    </div>

    <div v-if="loading" class="p-4 text-center text-sm text-slate-400">
      加载中...
    </div>

    <div v-else-if="!history.length" class="p-4 text-center text-sm text-slate-400">
      暂无查询历史
    </div>

    <div v-else class="history-list">
      <button
        v-for="item in history"
        :key="item.id"
        type="button"
        class="history-item"
        @click="useSql(item)"
      >
        <div class="history-sql">{{ item.sql }}</div>
        <div class="history-meta">
          <span :class="item.success ? 'text-emerald-600' : 'text-red-600'">
            {{ item.success ? '✓' : '✗' }}
          </span>
          <span class="text-slate-400">{{ item.elapsedMs }}ms</span>
          <span class="text-slate-400">{{ formatTime(item.executedAt) }}</span>
        </div>
      </button>
    </div>
  </div>
</template>

<style scoped>
.sql-history-panel {
  display: flex;
  flex-direction: column;
  height: 100%;
  border-left: 1px solid #e2e8f0;
  background: #fff;
}

.panel-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 12px;
  border-bottom: 1px solid #e2e8f0;
}

.panel-title {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  font-weight: 600;
  color: #334155;
}

.panel-actions {
  display: flex;
  gap: 2px;
}

.history-list {
  flex: 1;
  overflow-y: auto;
}

.history-item {
  display: block;
  width: 100%;
  padding: 8px 12px;
  text-align: left;
  border-bottom: 1px solid #f1f5f9;
  cursor: pointer;
  transition: background 0.15s;
  background: none;
  border-left: none;
  border-right: none;
  border-top: none;
}

.history-item:hover {
  background: #f8fafc;
}

.history-sql {
  font-family: 'JetBrains Mono', 'Fira Code', Consolas, monospace;
  font-size: 12px;
  color: #334155;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.history-meta {
  display: flex;
  gap: 8px;
  margin-top: 4px;
  font-size: 11px;
}
</style>
