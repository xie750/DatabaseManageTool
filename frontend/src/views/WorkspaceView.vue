<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue';
import { useRouter } from 'vue-router';
import {
  AlertTriangle,
  Braces,
  ChevronRight,
  CirclePlus,
  Columns3,
  Database,
  FolderOpen,
  LogOut,
  Pencil,
  RefreshCcw,
  Rows3,
  Save,
  Settings2,
  Table2,
  Trash2,
  X
} from 'lucide-vue-next';
import { closeConnection } from '../api/connection';
import { createDatabase, dropDatabase, listDatabases, updateDatabase } from '../api/database';
import { createTable, dropTable, getTable, listTables } from '../api/table';
import { deleteRow, insertRow, pageRows, updateRow } from '../api/data';
import { connectionStore, setConnection } from '../stores/connectionStore';
import { schemaStore, selectDatabase, selectTable } from '../stores/schemaStore';
import type { ColumnDefinition, CreateTableRequest } from '../types/table';
import type { RowData } from '../types/data';

type ToastKind = 'success' | 'error' | 'info';
type ConfirmVariant = 'danger' | 'default';

const router = useRouter();
const loading = ref(false);
const activeTab = ref<'structure' | 'data'>('structure');
const databaseDialog = ref(false);
const databaseDialogMode = ref<'create' | 'edit'>('create');
const tableDialog = ref(false);
const rowDialog = ref(false);
const rowDialogMode = ref<'create' | 'edit'>('create');
const editingRow = ref<RowData | null>(null);

const toast = reactive({
  show: false,
  kind: 'info' as ToastKind,
  title: '',
  message: ''
});

const confirmDialog = reactive({
  open: false,
  title: '',
  description: '',
  confirmText: '确认',
  variant: 'danger' as ConfirmVariant,
  resolver: null as ((value: boolean) => void) | null
});

const databaseForm = reactive({
  databaseName: '',
  charset: 'utf8mb4',
  collation: 'utf8mb4_general_ci'
});

const tableForm = reactive<CreateTableRequest>({
  tableName: '',
  comment: '',
  columns: []
});

const rowForm = reactive<Record<string, string>>({});

const typeOptions = ['int', 'bigint', 'decimal', 'double', 'varchar', 'char', 'text', 'longtext', 'date', 'datetime', 'timestamp', 'time', 'boolean'];
const connection = computed(() => connectionStore.connection);
const primaryKey = computed(() => schemaStore.tableDetail?.columns.find((column) => column.primaryKey)?.name || '');
const hasPrimaryKey = computed(() => Boolean(primaryKey.value));

const currentObjectLabel = computed(() => schemaStore.currentTable || schemaStore.currentDatabase || '未选择');
const tableRows = computed(() => schemaStore.rows.records);

let toastTimer: number | undefined;

function showToast(kind: ToastKind, title: string, message = '') {
  toast.show = true;
  toast.kind = kind;
  toast.title = title;
  toast.message = message;
  window.clearTimeout(toastTimer);
  toastTimer = window.setTimeout(() => {
    toast.show = false;
  }, 3600);
}

function askConfirm(options: {
  title: string;
  description: string;
  confirmText?: string;
  variant?: ConfirmVariant;
}) {
  confirmDialog.open = true;
  confirmDialog.title = options.title;
  confirmDialog.description = options.description;
  confirmDialog.confirmText = options.confirmText || '确认';
  confirmDialog.variant = options.variant || 'danger';
  return new Promise<boolean>((resolve) => {
    confirmDialog.resolver = resolve;
  });
}

function resolveConfirm(value: boolean) {
  confirmDialog.open = false;
  confirmDialog.resolver?.(value);
  confirmDialog.resolver = null;
}

function newColumn(): ColumnDefinition {
  return {
    name: '',
    dataType: 'varchar',
    length: 50,
    precision: null,
    scale: null,
    primaryKey: false,
    autoIncrement: false,
    nullable: true,
    defaultValue: null,
    comment: ''
  };
}

function resetTableForm() {
  tableForm.tableName = '';
  tableForm.comment = '';
  tableForm.columns = [newColumn()];
}

function setRowForm(row?: RowData | null) {
  Object.keys(rowForm).forEach((key) => delete rowForm[key]);
  for (const column of schemaStore.tableDetail?.columns || []) {
    if (rowDialogMode.value === 'create' && column.autoIncrement) continue;
    const value = row?.[column.name];
    rowForm[column.name] = value == null ? '' : String(value);
  }
}

async function guarded(action: () => Promise<void>, success?: string) {
  loading.value = true;
  try {
    await action();
    if (success) showToast('success', success);
  } catch (error) {
    showToast('error', '操作失败', (error as Error).message);
  } finally {
    loading.value = false;
  }
}

async function refreshDatabases() {
  if (!connection.value) return;
  await guarded(async () => {
    schemaStore.databases = await listDatabases(connection.value!.connectionId);
    if (schemaStore.currentDatabase) {
      schemaStore.tables = await listTables(connection.value!.connectionId, schemaStore.currentDatabase);
    }
  });
}

async function chooseDatabase(databaseName: string) {
  if (!connection.value) return;
  await guarded(async () => {
    selectDatabase(databaseName);
    schemaStore.tables = await listTables(connection.value!.connectionId, databaseName);
    activeTab.value = 'structure';
  });
}

async function chooseTable(tableName: string) {
  if (!connection.value || !schemaStore.currentDatabase) return;
  await guarded(async () => {
    selectTable(tableName);
    schemaStore.tableDetail = await getTable(connection.value!.connectionId, schemaStore.currentDatabase, tableName);
    schemaStore.rows = await pageRows(connection.value!.connectionId, schemaStore.currentDatabase, tableName, 1, 20);
    activeTab.value = 'data';
  });
}

function openDatabaseDialog(mode: 'create' | 'edit') {
  databaseDialogMode.value = mode;
  databaseForm.databaseName = mode === 'edit' ? schemaStore.currentDatabase : '';
  databaseForm.charset = 'utf8mb4';
  databaseForm.collation = 'utf8mb4_general_ci';
  databaseDialog.value = true;
}

async function submitDatabase() {
  if (!connection.value) return;
  await guarded(async () => {
    if (databaseDialogMode.value === 'create') {
      await createDatabase(connection.value!.connectionId, databaseForm);
    } else {
      const confirmed = await askConfirm({
        title: '修改数据库配置',
        description: '确认修改当前数据库的字符集和排序规则？该操作可能影响后续写入行为。',
        confirmText: '确认修改',
        variant: 'default'
      });
      if (!confirmed) return;
      await updateDatabase(connection.value!.connectionId, schemaStore.currentDatabase, {
        charset: databaseForm.charset,
        collation: databaseForm.collation,
        confirm: true
      });
    }
    databaseDialog.value = false;
    await refreshDatabases();
  }, '数据库配置已保存');
}

async function removeDatabase() {
  if (!connection.value || !schemaStore.currentDatabase) return;
  const confirmed = await askConfirm({
    title: '删除数据库',
    description: `确认删除数据库 ${schemaStore.currentDatabase}？该操作不可恢复。`,
    confirmText: '确认删除'
  });
  if (!confirmed) return;
  await guarded(async () => {
    await dropDatabase(connection.value!.connectionId, schemaStore.currentDatabase);
    selectDatabase('');
    schemaStore.tables = [];
    await refreshDatabases();
  }, '数据库已删除');
}

async function submitTable() {
  if (!connection.value || !schemaStore.currentDatabase) return;
  await guarded(async () => {
    await createTable(connection.value!.connectionId, schemaStore.currentDatabase, JSON.parse(JSON.stringify(tableForm)));
    tableDialog.value = false;
    schemaStore.tables = await listTables(connection.value!.connectionId, schemaStore.currentDatabase);
  }, '数据表已创建');
}

async function removeTable() {
  if (!connection.value || !schemaStore.currentDatabase || !schemaStore.currentTable) return;
  const confirmed = await askConfirm({
    title: '删除数据表',
    description: `确认删除数据表 ${schemaStore.currentTable}？表结构和数据都会被移除。`,
    confirmText: '确认删除'
  });
  if (!confirmed) return;
  await guarded(async () => {
    await dropTable(connection.value!.connectionId, schemaStore.currentDatabase, schemaStore.currentTable);
    schemaStore.currentTable = '';
    schemaStore.tableDetail = null;
    schemaStore.rows = { page: 1, pageSize: 20, total: 0, records: [] };
    schemaStore.tables = await listTables(connection.value!.connectionId, schemaStore.currentDatabase);
  }, '数据表已删除');
}

async function refreshRows(page = schemaStore.rows.page) {
  if (!connection.value || !schemaStore.currentDatabase || !schemaStore.currentTable) return;
  await guarded(async () => {
    schemaStore.rows = await pageRows(connection.value!.connectionId, schemaStore.currentDatabase, schemaStore.currentTable, page, schemaStore.rows.pageSize);
  });
}

function openRowDialog(mode: 'create' | 'edit', row: RowData | null = null) {
  rowDialogMode.value = mode;
  editingRow.value = row;
  setRowForm(row);
  rowDialog.value = true;
}

async function submitRow() {
  if (!connection.value || !schemaStore.currentDatabase || !schemaStore.currentTable) return;
  await guarded(async () => {
    const row = { ...rowForm };
    if (rowDialogMode.value === 'create') {
      await insertRow(connection.value!.connectionId, schemaStore.currentDatabase, schemaStore.currentTable, { row });
    } else {
      await updateRow(connection.value!.connectionId, schemaStore.currentDatabase, schemaStore.currentTable, {
        primaryKey: primaryKey.value,
        primaryValue: editingRow.value?.[primaryKey.value],
        row,
        confirm: true
      });
    }
    rowDialog.value = false;
    await refreshRows();
  }, '行数据已保存');
}

async function removeRow(row: RowData) {
  if (!connection.value || !schemaStore.currentDatabase || !schemaStore.currentTable || !primaryKey.value) return;
  const confirmed = await askConfirm({
    title: '删除行数据',
    description: '确认删除这行数据？该操作会立即写入数据库。',
    confirmText: '确认删除'
  });
  if (!confirmed) return;
  await guarded(async () => {
    await deleteRow(connection.value!.connectionId, schemaStore.currentDatabase, schemaStore.currentTable, {
      primaryKey: primaryKey.value,
      primaryValue: row[primaryKey.value],
      confirm: true
    });
    await refreshRows();
  }, '行数据已删除');
}

function addColumn() {
  tableForm.columns.push(newColumn());
}

function removeColumn(index: number) {
  if (tableForm.columns.length > 1) {
    tableForm.columns.splice(index, 1);
  }
}

function displayValue(value: unknown) {
  if (value == null) return 'NULL';
  if (typeof value === 'object') return JSON.stringify(value);
  return String(value);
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
  <main class="grid min-h-dvh grid-cols-[300px_minmax(0,1fr)] bg-slate-50 max-lg:grid-cols-1">
    <aside class="flex min-h-dvh flex-col border-r border-slate-200 bg-white max-lg:min-h-0 max-lg:border-b max-lg:border-r-0">
      <div class="flex h-[72px] items-center gap-3 border-b border-slate-200 px-4">
        <div class="grid h-10 w-10 place-items-center rounded-lg bg-teal-50 text-teal-700">
          <Database :size="22" />
        </div>
        <div class="min-w-0">
          <p class="font-semibold text-slate-950">Web MySQL</p>
          <p class="truncate text-xs text-slate-500">{{ connection?.host }}:{{ connection?.port }}</p>
        </div>
      </div>

      <div class="grid grid-cols-2 gap-2 border-b border-slate-200 p-3">
        <button class="ui-button ui-button-secondary" type="button" :disabled="loading" @click="refreshDatabases">
          <RefreshCcw />
          刷新
        </button>
        <button class="ui-button ui-button-primary" type="button" @click="openDatabaseDialog('create')">
          <CirclePlus />
          新建库
        </button>
      </div>

      <div class="min-h-0 flex-1 overflow-auto p-3">
        <div v-if="!schemaStore.databases.length" class="ui-empty min-h-[180px]">
          <div>
            <FolderOpen class="mx-auto mb-2 text-slate-400" :size="24" />
            <p>暂无数据库</p>
          </div>
        </div>

        <div v-else class="grid gap-1">
          <div v-for="database in schemaStore.databases" :key="database.name">
            <button
              class="flex min-h-10 w-full items-center gap-2 rounded-md px-2 text-left text-sm font-semibold text-slate-700 hover:bg-slate-100"
              :class="{ 'bg-teal-50 text-teal-800': database.name === schemaStore.currentDatabase }"
              type="button"
              @click="chooseDatabase(database.name)"
            >
              <ChevronRight
                :size="15"
                class="transition-transform"
                :class="{ 'rotate-90': database.name === schemaStore.currentDatabase }"
              />
              <Database :size="16" />
              <span class="truncate">{{ database.name }}</span>
            </button>

            <div v-if="database.name === schemaStore.currentDatabase" class="ml-7 mt-1 grid gap-1 border-l border-slate-200 pl-2">
              <button
                v-for="table in schemaStore.tables"
                :key="table.name"
                class="flex min-h-9 w-full items-center gap-2 rounded-md px-2 text-left text-sm text-slate-600 hover:bg-slate-100"
                :class="{ 'bg-slate-900 text-white hover:bg-slate-900': table.name === schemaStore.currentTable }"
                type="button"
                @click="chooseTable(table.name)"
              >
                <Table2 :size="15" />
                <span class="truncate">{{ table.name }}</span>
              </button>
              <p v-if="!schemaStore.tables.length" class="px-2 py-3 text-sm text-slate-400">当前库暂无表</p>
            </div>
          </div>
        </div>
      </div>
    </aside>

    <section class="min-w-0">
      <header class="sticky top-0 z-20 flex min-h-[72px] items-center justify-between gap-4 border-b border-slate-200 bg-white/92 px-5 backdrop-blur max-md:flex-col max-md:items-start max-md:py-4">
        <div class="min-w-0">
          <div class="flex flex-wrap items-center gap-2 text-sm text-slate-500">
            <span>连接</span>
            <ChevronRight :size="14" />
            <span>{{ schemaStore.currentDatabase || '未选择数据库' }}</span>
            <template v-if="schemaStore.currentTable">
              <ChevronRight :size="14" />
              <span class="font-semibold text-slate-950">{{ schemaStore.currentTable }}</span>
            </template>
          </div>
          <p class="mt-1 text-xs text-slate-500">{{ connection?.username }} · MySQL Console</p>
        </div>
        <button class="ui-button ui-button-secondary" type="button" @click="logout">
          <LogOut />
          断开连接
        </button>
      </header>

      <div class="grid gap-4 p-5">
        <div class="grid gap-3 md:grid-cols-3">
          <div class="ui-panel p-4">
            <p class="text-sm text-slate-500">数据库</p>
            <strong class="mt-2 block truncate text-2xl text-slate-950">{{ schemaStore.databases.length }}</strong>
          </div>
          <div class="ui-panel p-4">
            <p class="text-sm text-slate-500">当前表数量</p>
            <strong class="mt-2 block truncate text-2xl text-slate-950">{{ schemaStore.tables.length }}</strong>
          </div>
          <div class="ui-panel p-4">
            <p class="text-sm text-slate-500">当前对象</p>
            <strong class="mt-2 block truncate text-2xl text-slate-950">{{ currentObjectLabel }}</strong>
          </div>
        </div>

        <div v-if="!schemaStore.currentDatabase" class="ui-empty">
          <div>
            <Database class="mx-auto mb-3 text-slate-400" :size="30" />
            <p class="font-semibold text-slate-700">请选择左侧数据库，或新建一个数据库</p>
            <p class="mt-1 text-sm text-slate-500">选中数据库后会加载表列表和后续操作入口。</p>
          </div>
        </div>

        <template v-else>
          <section class="ui-card overflow-hidden">
            <div class="flex items-center justify-between gap-4 border-b border-slate-200 p-4 max-xl:flex-col max-xl:items-start">
              <div class="min-w-0">
                <h1 class="truncate text-lg font-semibold text-slate-950">{{ schemaStore.currentDatabase }}</h1>
                <p class="mt-1 text-sm text-slate-500">数据库配置与表管理</p>
              </div>
              <div class="flex flex-wrap gap-2">
                <button class="ui-button ui-button-secondary" type="button" @click="openDatabaseDialog('edit')">
                  <Settings2 />
                  库配置
                </button>
                <button class="ui-button ui-button-danger" type="button" @click="removeDatabase">
                  <Trash2 />
                  删除库
                </button>
                <button class="ui-button ui-button-primary" type="button" @click="resetTableForm(); tableDialog = true">
                  <CirclePlus />
                  创建表
                </button>
                <button class="ui-button ui-button-danger" type="button" :disabled="!schemaStore.currentTable" @click="removeTable">
                  <Trash2 />
                  删除表
                </button>
              </div>
            </div>

            <div class="p-4">
              <div class="ui-table-wrap max-h-[310px]">
                <table class="ui-table">
                  <thead>
                    <tr>
                      <th>表名</th>
                      <th>备注</th>
                      <th>预估行数</th>
                      <th>创建时间</th>
                      <th>更新时间</th>
                    </tr>
                  </thead>
                  <tbody>
                    <tr
                      v-for="table in schemaStore.tables"
                      :key="table.name"
                      :class="{ 'is-active': table.name === schemaStore.currentTable }"
                      @click="chooseTable(table.name)"
                    >
                      <td class="font-semibold text-teal-700">{{ table.name }}</td>
                      <td class="truncate-cell text-slate-600">{{ table.comment || '-' }}</td>
                      <td>{{ table.rowsCount }}</td>
                      <td class="text-slate-500">{{ table.createTime || '-' }}</td>
                      <td class="text-slate-500">{{ table.updateTime || '-' }}</td>
                    </tr>
                    <tr v-if="!schemaStore.tables.length">
                      <td colspan="5" class="text-center text-slate-500">暂无数据表</td>
                    </tr>
                  </tbody>
                </table>
              </div>
            </div>
          </section>

          <section class="ui-card overflow-hidden">
            <div class="flex items-center justify-between gap-4 border-b border-slate-200 p-4 max-lg:flex-col max-lg:items-start">
              <div class="min-w-0">
                <h2 class="truncate text-lg font-semibold text-slate-950">{{ schemaStore.currentTable || '表详情' }}</h2>
                <p class="mt-1 text-sm text-slate-500">
                  {{ hasPrimaryKey ? `主键：${primaryKey}` : '无主键表仅支持查询与新增' }}
                </p>
              </div>
              <div class="flex flex-wrap gap-2">
                <button class="ui-button ui-button-secondary" type="button" :disabled="!schemaStore.currentTable || loading" @click="refreshRows()">
                  <RefreshCcw />
                  刷新数据
                </button>
                <button class="ui-button ui-button-primary" type="button" :disabled="!schemaStore.currentTable" @click="openRowDialog('create')">
                  <CirclePlus />
                  新增行
                </button>
              </div>
            </div>

            <div v-if="!schemaStore.currentTable" class="p-4">
              <div class="ui-empty">
                <div>
                  <Table2 class="mx-auto mb-3 text-slate-400" :size="30" />
                  <p class="font-semibold text-slate-700">请选择数据表查看结构和数据</p>
                </div>
              </div>
            </div>

            <div v-else>
              <div class="border-b border-slate-200 px-4 pt-3">
                <div class="inline-flex rounded-lg border border-slate-200 bg-slate-100 p-1">
                  <button
                    class="ui-button min-h-8 px-3"
                    :class="activeTab === 'structure' ? 'bg-white shadow-sm' : 'ui-button-ghost'"
                    type="button"
                    @click="activeTab = 'structure'"
                  >
                    <Columns3 />
                    表结构
                  </button>
                  <button
                    class="ui-button min-h-8 px-3"
                    :class="activeTab === 'data' ? 'bg-white shadow-sm' : 'ui-button-ghost'"
                    type="button"
                    @click="activeTab = 'data'"
                  >
                    <Rows3 />
                    表数据
                  </button>
                </div>
              </div>

              <div class="p-4">
                <div v-if="activeTab === 'structure'" class="ui-table-wrap">
                  <table class="ui-table">
                    <thead>
                      <tr>
                        <th>字段名</th>
                        <th>字段类型</th>
                        <th>约束</th>
                        <th>默认值</th>
                        <th>备注</th>
                      </tr>
                    </thead>
                    <tbody>
                      <tr v-for="column in schemaStore.tableDetail?.columns || []" :key="column.name">
                        <td class="font-semibold text-slate-950">{{ column.name }}</td>
                        <td><code class="rounded bg-slate-100 px-2 py-1 text-xs">{{ column.columnType }}</code></td>
                        <td>
                          <div class="flex flex-wrap gap-1.5">
                            <span v-if="column.primaryKey" class="ui-badge ui-badge-primary">主键</span>
                            <span v-if="column.autoIncrement" class="ui-badge">自增</span>
                            <span v-if="!column.nullable" class="ui-badge ui-badge-warning">非空</span>
                            <span v-if="column.nullable && !column.primaryKey && !column.autoIncrement" class="text-sm text-slate-400">-</span>
                          </div>
                        </td>
                        <td class="text-slate-600">{{ column.defaultValue ?? '-' }}</td>
                        <td class="truncate-cell text-slate-600">{{ column.comment || '-' }}</td>
                      </tr>
                    </tbody>
                  </table>
                </div>

                <div v-else class="grid gap-3">
                  <div v-if="schemaStore.currentTable && !hasPrimaryKey" class="flex gap-3 rounded-lg border border-amber-200 bg-amber-50 p-3 text-amber-900">
                    <AlertTriangle class="mt-0.5 shrink-0" :size="18" />
                    <p class="text-sm">当前表没有主键，行级修改和删除已禁用。</p>
                  </div>

                  <div class="ui-table-wrap max-h-[520px]">
                    <table class="ui-table">
                      <thead>
                        <tr>
                          <th v-for="column in schemaStore.tableDetail?.columns || []" :key="column.name">{{ column.name }}</th>
                          <th class="sticky right-0 bg-slate-50">操作</th>
                        </tr>
                      </thead>
                      <tbody>
                        <tr v-for="(row, rowIndex) in tableRows" :key="rowIndex">
                          <td v-for="column in schemaStore.tableDetail?.columns || []" :key="column.name" class="truncate-cell">
                            {{ displayValue(row[column.name]) }}
                          </td>
                          <td class="sticky right-0 bg-white">
                            <div class="flex gap-2">
                              <button class="ui-button ui-button-link" type="button" :disabled="!hasPrimaryKey" @click="openRowDialog('edit', row)">
                                编辑
                              </button>
                              <button class="ui-button ui-button-link text-red-600" type="button" :disabled="!hasPrimaryKey" @click="removeRow(row)">
                                删除
                              </button>
                            </div>
                          </td>
                        </tr>
                        <tr v-if="!tableRows.length">
                          <td :colspan="(schemaStore.tableDetail?.columns.length || 0) + 1" class="text-center text-slate-500">暂无行数据</td>
                        </tr>
                      </tbody>
                    </table>
                  </div>

                  <div class="flex items-center justify-end gap-2">
                    <span class="text-sm text-slate-500">共 {{ schemaStore.rows.total }} 条</span>
                    <button class="ui-button ui-button-secondary" type="button" :disabled="schemaStore.rows.page <= 1" @click="refreshRows(schemaStore.rows.page - 1)">
                      上一页
                    </button>
                    <span class="ui-badge">第 {{ schemaStore.rows.page }} 页</span>
                    <button
                      class="ui-button ui-button-secondary"
                      type="button"
                      :disabled="schemaStore.rows.page * schemaStore.rows.pageSize >= schemaStore.rows.total"
                      @click="refreshRows(schemaStore.rows.page + 1)"
                    >
                      下一页
                    </button>
                  </div>
                </div>
              </div>
            </div>
          </section>
        </template>
      </div>
    </section>

    <div v-if="databaseDialog" class="app-dialog-backdrop" role="dialog" aria-modal="true">
      <section class="app-dialog">
        <div class="flex items-center justify-between border-b border-slate-200 p-5">
          <div>
            <h2 class="text-lg font-semibold text-slate-950">{{ databaseDialogMode === 'create' ? '新建数据库' : '修改数据库配置' }}</h2>
            <p class="mt-1 text-sm text-slate-500">设置字符集与排序规则</p>
          </div>
          <button class="ui-button ui-button-ghost" type="button" aria-label="关闭" @click="databaseDialog = false">
            <X />
          </button>
        </div>
        <div class="grid gap-4 p-5">
          <div>
            <label class="ui-label" for="database-name">数据库名</label>
            <input id="database-name" v-model.trim="databaseForm.databaseName" class="ui-input" :disabled="databaseDialogMode === 'edit'" />
          </div>
          <div>
            <label class="ui-label" for="database-charset">字符集</label>
            <select id="database-charset" v-model="databaseForm.charset" class="ui-select">
              <option value="utf8mb4">utf8mb4</option>
              <option value="utf8">utf8</option>
            </select>
          </div>
          <div>
            <label class="ui-label" for="database-collation">排序规则</label>
            <select id="database-collation" v-model="databaseForm.collation" class="ui-select">
              <option v-if="databaseForm.charset === 'utf8mb4'" value="utf8mb4_general_ci">utf8mb4_general_ci</option>
              <option v-if="databaseForm.charset === 'utf8mb4'" value="utf8mb4_unicode_ci">utf8mb4_unicode_ci</option>
              <option v-if="databaseForm.charset === 'utf8mb4'" value="utf8mb4_0900_ai_ci">utf8mb4_0900_ai_ci</option>
              <option v-if="databaseForm.charset === 'utf8'" value="utf8_general_ci">utf8_general_ci</option>
              <option v-if="databaseForm.charset === 'utf8'" value="utf8_unicode_ci">utf8_unicode_ci</option>
            </select>
          </div>
        </div>
        <div class="flex justify-end gap-2 border-t border-slate-200 p-4">
          <button class="ui-button ui-button-secondary" type="button" @click="databaseDialog = false">取消</button>
          <button class="ui-button ui-button-primary" type="button" :disabled="loading" @click="submitDatabase">
            <Save />
            保存
          </button>
        </div>
      </section>
    </div>

    <div v-if="tableDialog" class="app-dialog-backdrop" role="dialog" aria-modal="true">
      <section class="app-dialog app-dialog-lg">
        <div class="flex items-center justify-between border-b border-slate-200 p-5">
          <div>
            <h2 class="text-lg font-semibold text-slate-950">创建数据表</h2>
            <p class="mt-1 text-sm text-slate-500">定义表名、备注和字段约束</p>
          </div>
          <button class="ui-button ui-button-ghost" type="button" aria-label="关闭" @click="tableDialog = false">
            <X />
          </button>
        </div>
        <div class="grid gap-4 p-5">
          <div class="grid gap-4 md:grid-cols-[minmax(0,1fr)_260px]">
            <div>
              <label class="ui-label" for="table-name">表名</label>
              <input id="table-name" v-model.trim="tableForm.tableName" class="ui-input" />
            </div>
            <div>
              <label class="ui-label" for="table-comment">表备注</label>
              <input id="table-comment" v-model.trim="tableForm.comment" class="ui-input" />
            </div>
          </div>

          <div class="flex items-center justify-between gap-3">
            <h3 class="font-semibold text-slate-950">字段设计</h3>
            <button class="ui-button ui-button-secondary" type="button" @click="addColumn">
              <CirclePlus />
              添加字段
            </button>
          </div>

          <div class="ui-table-wrap max-h-[440px]">
            <table class="ui-table min-w-[1040px]">
              <thead>
                <tr>
                  <th>字段名</th>
                  <th>类型</th>
                  <th>长度</th>
                  <th>精度</th>
                  <th>小数</th>
                  <th>主键</th>
                  <th>自增</th>
                  <th>可空</th>
                  <th>默认值</th>
                  <th>备注</th>
                  <th>操作</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="(column, index) in tableForm.columns" :key="index">
                  <td><input v-model.trim="column.name" class="ui-input" /></td>
                  <td>
                    <select v-model="column.dataType" class="ui-select">
                      <option v-for="type in typeOptions" :key="type" :value="type">{{ type }}</option>
                    </select>
                  </td>
                  <td><input v-model.number="column.length" class="ui-input" type="number" min="1" /></td>
                  <td><input v-model.number="column.precision" class="ui-input" type="number" min="1" /></td>
                  <td><input v-model.number="column.scale" class="ui-input" type="number" min="0" /></td>
                  <td class="text-center"><input v-model="column.primaryKey" type="checkbox" /></td>
                  <td class="text-center"><input v-model="column.autoIncrement" type="checkbox" /></td>
                  <td class="text-center"><input v-model="column.nullable" type="checkbox" /></td>
                  <td><input v-model.trim="column.defaultValue" class="ui-input" /></td>
                  <td><input v-model.trim="column.comment" class="ui-input" /></td>
                  <td>
                    <button class="ui-button ui-button-link text-red-600" type="button" :disabled="tableForm.columns.length <= 1" @click="removeColumn(index)">
                      删除
                    </button>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>
        </div>
        <div class="flex justify-end gap-2 border-t border-slate-200 p-4">
          <button class="ui-button ui-button-secondary" type="button" @click="tableDialog = false">取消</button>
          <button class="ui-button ui-button-primary" type="button" :disabled="loading" @click="submitTable">
            <Braces />
            创建
          </button>
        </div>
      </section>
    </div>

    <div v-if="rowDialog" class="app-dialog-backdrop" role="dialog" aria-modal="true">
      <section class="app-dialog">
        <div class="flex items-center justify-between border-b border-slate-200 p-5">
          <div>
            <h2 class="text-lg font-semibold text-slate-950">{{ rowDialogMode === 'create' ? '新增行数据' : '编辑行数据' }}</h2>
            <p class="mt-1 text-sm text-slate-500">按字段写入当前数据表</p>
          </div>
          <button class="ui-button ui-button-ghost" type="button" aria-label="关闭" @click="rowDialog = false">
            <X />
          </button>
        </div>
        <div class="grid max-h-[58vh] gap-4 overflow-auto p-5">
          <div
            v-for="column in schemaStore.tableDetail?.columns || []"
            v-show="!(rowDialogMode === 'create' && column.autoIncrement)"
            :key="column.name"
          >
            <label class="ui-label" :for="`row-${column.name}`">{{ column.name }} · {{ column.columnType }}</label>
            <input
              :id="`row-${column.name}`"
              v-model="rowForm[column.name]"
              class="ui-input"
              :disabled="rowDialogMode === 'edit' && column.primaryKey"
            />
          </div>
        </div>
        <div class="flex justify-end gap-2 border-t border-slate-200 p-4">
          <button class="ui-button ui-button-secondary" type="button" @click="rowDialog = false">取消</button>
          <button class="ui-button ui-button-primary" type="button" :disabled="loading" @click="submitRow">
            <Pencil v-if="rowDialogMode === 'edit'" />
            <CirclePlus v-else />
            保存
          </button>
        </div>
      </section>
    </div>

    <div v-if="confirmDialog.open" class="app-dialog-backdrop" role="alertdialog" aria-modal="true">
      <section class="app-dialog max-w-[460px]">
        <div class="p-5">
          <div class="flex gap-3">
            <div
              class="grid h-10 w-10 shrink-0 place-items-center rounded-lg"
              :class="confirmDialog.variant === 'danger' ? 'bg-red-50 text-red-600' : 'bg-teal-50 text-teal-700'"
            >
              <AlertTriangle :size="21" />
            </div>
            <div>
              <h2 class="text-lg font-semibold text-slate-950">{{ confirmDialog.title }}</h2>
              <p class="mt-2 text-sm leading-6 text-slate-600">{{ confirmDialog.description }}</p>
            </div>
          </div>
        </div>
        <div class="flex justify-end gap-2 border-t border-slate-200 p-4">
          <button class="ui-button ui-button-secondary" type="button" @click="resolveConfirm(false)">取消</button>
          <button
            class="ui-button"
            :class="confirmDialog.variant === 'danger' ? 'ui-button-danger' : 'ui-button-primary'"
            type="button"
            @click="resolveConfirm(true)"
          >
            {{ confirmDialog.confirmText }}
          </button>
        </div>
      </section>
    </div>

    <div
      v-if="toast.show"
      class="app-toast"
      :class="{
        'border-emerald-200': toast.kind === 'success',
        'border-red-200': toast.kind === 'error'
      }"
      role="status"
      aria-live="polite"
    >
      <p class="font-semibold text-slate-950">{{ toast.title }}</p>
      <p v-if="toast.message" class="mt-1 text-sm text-slate-600">{{ toast.message }}</p>
    </div>
  </main>
</template>
