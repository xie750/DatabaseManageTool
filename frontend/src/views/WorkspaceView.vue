<script setup lang="ts">
import { computed, onMounted, ref } from 'vue';
import { useRouter } from 'vue-router';
import { LogOut, Plus, Trash2 } from 'lucide-vue-next';
import { closeConnection } from '../api/connection';
import { createDatabase, dropDatabase, listDatabases, updateDatabase } from '../api/database';
import { createTable, dropTable, getTable, listTables } from '../api/table';
import { deleteRow, insertRow, pageRows, updateRow } from '../api/data';
import SidebarTree from '../components/layout/SidebarTree.vue';
import DatabaseToolbar from '../components/database/DatabaseToolbar.vue';
import DatabaseDialog from '../components/database/DatabaseDialog.vue';
import TableList from '../components/table/TableList.vue';
import TableDesigner from '../components/table/TableDesigner.vue';
import TableStructure from '../components/table/TableStructure.vue';
import DataGrid from '../components/data/DataGrid.vue';
import RowEditor from '../components/data/RowEditor.vue';
import { connectionStore, setConnection } from '../stores/connectionStore';
import { schemaStore, selectDatabase, selectTable } from '../stores/schemaStore';
import type { RowData } from '../types/data';
import type { CreateTableRequest } from '../types/table';

const router = useRouter();
const loading = ref(false);
const toast = ref('');
const databaseDialog = ref(false);
const databaseDialogMode = ref<'create' | 'edit'>('create');
const tableDesigner = ref(false);
const rowEditor = ref(false);
const rowEditorMode = ref<'create' | 'edit'>('create');
const editingRow = ref<RowData | null>(null);

const connection = computed(() => connectionStore.connection);
const primaryKey = computed(() => schemaStore.tableDetail?.columns.find((column) => column.primaryKey)?.name || '');

function notify(message: string) {
  toast.value = message;
  window.setTimeout(() => {
    if (toast.value === message) {
      toast.value = '';
    }
  }, 2600);
}

async function guarded(action: () => Promise<void>, success?: string) {
  loading.value = true;
  try {
    await action();
    if (success) notify(success);
  } catch (error) {
    notify((error as Error).message);
  } finally {
    loading.value = false;
  }
}

async function refreshDatabases() {
  if (!connection.value) return;
  await guarded(async () => {
    schemaStore.databases = await listDatabases(connection.value!.connectionId);
    if (schemaStore.currentDatabase) {
      await loadTables(schemaStore.currentDatabase);
    }
  });
}

async function loadTables(databaseName: string) {
  if (!connection.value) return;
  selectDatabase(databaseName);
  schemaStore.tables = await listTables(connection.value.connectionId, databaseName);
}

async function chooseDatabase(databaseName: string) {
  await guarded(async () => {
    await loadTables(databaseName);
  });
}

async function chooseTable(tableName: string) {
  if (!connection.value || !schemaStore.currentDatabase) return;
  await guarded(async () => {
    selectTable(tableName);
    schemaStore.tableDetail = await getTable(connection.value!.connectionId, schemaStore.currentDatabase, tableName);
    schemaStore.rows = await pageRows(connection.value!.connectionId, schemaStore.currentDatabase, tableName, 1, 20);
  });
}

function openDatabaseDialog(mode: 'create' | 'edit') {
  databaseDialogMode.value = mode;
  databaseDialog.value = true;
}

async function submitDatabase(payload: { databaseName: string; charset: string; collation: string }) {
  if (!connection.value) return;
  await guarded(async () => {
    if (databaseDialogMode.value === 'create') {
      await createDatabase(connection.value!.connectionId, payload);
    } else if (window.confirm('确认修改数据库字符集和排序规则？')) {
      await updateDatabase(connection.value!.connectionId, schemaStore.currentDatabase, {
        charset: payload.charset,
        collation: payload.collation,
        confirm: true
      });
    }
    databaseDialog.value = false;
    await refreshDatabases();
  }, '保存成功');
}

async function removeDatabase() {
  if (!connection.value || !schemaStore.currentDatabase) return;
  if (!window.confirm(`确认删除数据库 ${schemaStore.currentDatabase}？`)) return;
  await guarded(async () => {
    await dropDatabase(connection.value!.connectionId, schemaStore.currentDatabase);
    selectDatabase('');
    schemaStore.tables = [];
    await refreshDatabases();
  }, '删除成功');
}

async function submitTable(payload: CreateTableRequest) {
  if (!connection.value || !schemaStore.currentDatabase) return;
  await guarded(async () => {
    await createTable(connection.value!.connectionId, schemaStore.currentDatabase, payload);
    tableDesigner.value = false;
    await loadTables(schemaStore.currentDatabase);
  }, '建表成功');
}

async function removeTable() {
  if (!connection.value || !schemaStore.currentDatabase || !schemaStore.currentTable) return;
  if (!window.confirm(`确认删除数据表 ${schemaStore.currentTable}？`)) return;
  await guarded(async () => {
    await dropTable(connection.value!.connectionId, schemaStore.currentDatabase, schemaStore.currentTable);
    schemaStore.currentTable = '';
    schemaStore.tableDetail = null;
    await loadTables(schemaStore.currentDatabase);
  }, '删除成功');
}

async function refreshRows(page = schemaStore.rows.page) {
  if (!connection.value || !schemaStore.currentDatabase || !schemaStore.currentTable) return;
  await guarded(async () => {
    schemaStore.rows = await pageRows(connection.value!.connectionId, schemaStore.currentDatabase, schemaStore.currentTable, page, schemaStore.rows.pageSize);
  });
}

function openRowEditor(mode: 'create' | 'edit', row: RowData | null = null) {
  rowEditorMode.value = mode;
  editingRow.value = row;
  rowEditor.value = true;
}

async function submitRow(row: RowData) {
  if (!connection.value || !schemaStore.currentDatabase || !schemaStore.currentTable) return;
  await guarded(async () => {
    if (rowEditorMode.value === 'create') {
      await insertRow(connection.value!.connectionId, schemaStore.currentDatabase, schemaStore.currentTable, { row });
    } else {
      await updateRow(connection.value!.connectionId, schemaStore.currentDatabase, schemaStore.currentTable, {
        primaryKey: primaryKey.value,
        primaryValue: editingRow.value?.[primaryKey.value],
        row,
        confirm: true
      });
    }
    rowEditor.value = false;
    await refreshRows();
  }, '保存成功');
}

async function removeRow(row: RowData) {
  if (!connection.value || !schemaStore.currentDatabase || !schemaStore.currentTable || !primaryKey.value) return;
  if (!window.confirm('确认删除这行数据？')) return;
  await guarded(async () => {
    await deleteRow(connection.value!.connectionId, schemaStore.currentDatabase, schemaStore.currentTable, {
      primaryKey: primaryKey.value,
      primaryValue: row[primaryKey.value],
      confirm: true
    });
    await refreshRows();
  }, '删除成功');
}

async function logout() {
  if (connection.value) {
    await closeConnection(connection.value.connectionId).catch(() => undefined);
  }
  setConnection(null);
  await router.push('/');
}

onMounted(async () => {
  if (!connection.value) {
    await router.push('/');
    return;
  }
  await refreshDatabases();
});
</script>

<template>
  <main class="workspace">
    <SidebarTree
      :databases="schemaStore.databases"
      :tables="schemaStore.tables"
      :current-database="schemaStore.currentDatabase"
      :current-table="schemaStore.currentTable"
      :loading="loading"
      @refresh="refreshDatabases"
      @select-database="chooseDatabase"
      @select-table="chooseTable"
    />
    <section class="main-area">
      <header class="topbar">
        <div>
          <strong>{{ connection?.host }}:{{ connection?.port }}</strong>
          <span>{{ connection?.username }}</span>
        </div>
        <button @click="logout">
          <LogOut :size="16" />
          断开连接
        </button>
      </header>

      <DatabaseToolbar
        :current-database="schemaStore.currentDatabase"
        @create="openDatabaseDialog('create')"
        @edit="openDatabaseDialog('edit')"
        @drop="removeDatabase"
      />

      <section v-if="schemaStore.currentDatabase" class="panel">
        <header class="panel-header">
          <h2>{{ schemaStore.currentDatabase }}</h2>
          <div class="toolbar compact">
            <button class="primary" @click="tableDesigner = true">
              <Plus :size="16" />
              创建表
            </button>
            <button class="danger" :disabled="!schemaStore.currentTable" @click="removeTable">
              <Trash2 :size="16" />
              删除表
            </button>
          </div>
        </header>
        <TableList :tables="schemaStore.tables" :current-table="schemaStore.currentTable" @select="chooseTable" />
      </section>

      <div class="content-grid">
        <TableStructure :detail="schemaStore.tableDetail" />
        <DataGrid
          :columns="schemaStore.tableDetail?.columns || []"
          :rows="schemaStore.rows"
          :loading="loading"
          @refresh="refreshRows()"
          @create="openRowEditor('create')"
          @edit="openRowEditor('edit', $event)"
          @delete="removeRow"
          @page="refreshRows"
        />
      </div>
    </section>

    <DatabaseDialog
      :open="databaseDialog"
      :mode="databaseDialogMode"
      :database-name="schemaStore.currentDatabase"
      @close="databaseDialog = false"
      @submit="submitDatabase"
    />
    <TableDesigner :open="tableDesigner" @close="tableDesigner = false" @submit="submitTable" />
    <RowEditor
      :open="rowEditor"
      :mode="rowEditorMode"
      :columns="schemaStore.tableDetail?.columns || []"
      :row="editingRow"
      @close="rowEditor = false"
      @submit="submitRow"
    />
    <div v-if="toast" class="toast">{{ toast }}</div>
  </main>
</template>
