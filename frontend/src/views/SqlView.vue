<script setup lang="ts">
import { computed, onMounted, ref } from 'vue';
import {
  ChevronRight,
  CirclePlay,
  Code,
  Database,
  History,
  PanelRightClose,
  PanelRightOpen,
  Play,
  RotateCcw,
  Trash2
} from 'lucide-vue-next';
import SqlEditor from '../components/sql/SqlEditor.vue';
import SqlResultPanel from '../components/sql/SqlResultPanel.vue';
import SqlHistoryPanel from '../components/sql/SqlHistoryPanel.vue';
import { executeSql, type SqlExecuteResponse, type SqlExecuteRequest } from '../api/sql';
import { connectionStore } from '../stores/connectionStore';
import { schemaStore } from '../stores/schemaStore';
import type { SqlHistoryVO } from '../types/sql';

const sqlInput = ref('');
const result = ref<SqlExecuteResponse | null>(null);
const executing = ref(false);
const showHistory = ref(!window.matchMedia('(max-width: 768px)').matches);
const sqlEditorRef = ref<{ getExecutableSql: () => string } | null>(null);

const connection = computed(() => connectionStore.connection);
const currentDatabase = computed(() => schemaStore.currentDatabase);
const connectionLabel = computed(() => {
  if (!connection.value) return '未连接';
  return `${connection.value.host}:${connection.value.port}/${currentDatabase.value || '未选库'}`;
});

function failedSqlResult(message: string): SqlExecuteResponse {
  return {
    success: false,
    error: message,
    affectedRows: 0,
    elapsedMs: 0,
    columns: [],
    rows: [],
    totalRows: 0,
    page: 1,
    pageSize: 100
  };
}

async function execute(sql?: string) {
  if (!connection.value) return;
  const statement = (sql ?? sqlEditorRef.value?.getExecutableSql() ?? sqlInput.value).trim();
  if (!statement) return;
  executing.value = true;
  try {
    const request: SqlExecuteRequest = {
      sql: statement,
      databaseName: currentDatabase.value || undefined,
    };
    result.value = await executeSql(connection.value.connectionId, request);
  } catch (error) {
    result.value = failedSqlResult((error as Error).message || 'SQL 执行失败');
  } finally {
    executing.value = false;
  }
}

function loadFromHistory(sql: string) {
  sqlInput.value = sql;
}

function clearResult() {
  result.value = null;
}

onMounted(() => {
  if (currentDatabase.value) {
    sqlInput.value = 'SELECT * FROM `' + currentDatabase.value + '`.`table_name` LIMIT 20;';
  }
});
</script>

<template>
  <main class="sql-view">
    <header class="sql-header">
      <div class="header-left">
        <h1 class="text-lg font-semibold text-slate-950">SQL 编辑器</h1>
        <span class="text-sm text-slate-500">
          {{ connectionLabel }}
        </span>
      </div>
      <div class="header-actions">
        <button class="ui-button ui-button-secondary" type="button" @click="showHistory = !showHistory">
          <PanelRightOpen v-if="!showHistory" :size="16" />
          <PanelRightClose v-else :size="16" />
          历史
        </button>
        <button class="ui-button ui-button-primary" type="button" @click="execute()" :disabled="executing || !connection || !sqlInput.trim()">
          <Play :size="16" />
          {{ executing ? '执行中...' : '执行 (Ctrl+Enter)' }}
        </button>
      </div>
    </header>

    <div class="sql-body">
      <section class="editor-section">
        <div class="editor-wrap">
          <SqlEditor
            ref="sqlEditorRef"
            v-model="sqlInput"
            :connection-id="connection?.connectionId || ''"
            @execute="execute"
          />
        </div>
        <SqlResultPanel :result="result" :loading="executing" />
      </section>

      <aside v-if="showHistory" class="history-aside">
        <SqlHistoryPanel
          :connection-id="connection?.connectionId || ''"
          @load-sql="loadFromHistory"
          @close="showHistory = false"
        />
      </aside>
    </div>
  </main>
</template>

<style scoped>
.sql-view {
  display: flex;
  flex-direction: column;
  height: calc(100dvh - 48px);
  background: #f8fafc;
}

.sql-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 20px;
  border-bottom: 1px solid #e2e8f0;
  background: #fff;
  flex-shrink: 0;
}

.header-left {
  display: flex;
  align-items: baseline;
  gap: 12px;
}

.header-actions {
  display: flex;
  gap: 8px;
}

.sql-body {
  display: flex;
  flex: 1;
  min-height: 0;
}

.editor-section {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.editor-wrap {
  flex: 1;
  min-height: 200px;
  padding: 12px;
}

.history-aside {
  width: 300px;
  flex-shrink: 0;
  overflow: hidden;
}

@media (max-width: 768px) {
  .history-aside {
    position: fixed;
    right: 0;
    top: 74px;
    bottom: 0;
    z-index: 30;
    width: 300px;
    box-shadow: -4px 0 12px rgba(0, 0, 0, 0.1);
  }
}
</style>
