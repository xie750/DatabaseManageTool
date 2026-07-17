<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue';
import type { Component } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import {
  AlertTriangle,
  Braces,
  CheckCircle2,
  ChevronRight,
  CirclePlus,
  Code,
  Columns3,
  Database,
  FileCode,
  FileDown,
  FolderOpen,
  Info,
  LogOut,
  Network,
  PanelRightClose,
  PanelRightOpen,
  Pencil,
  Play,
  RefreshCcw,
  Rows3,
  Save,
  Settings2,
  Table2,
  Trash2,
  X,
  XCircle,
  Zap
} from 'lucide-vue-next';
import { closeConnection } from '../api/connection';
import { createDatabase, createFunction, dropDatabase, dropFunction, exportDatabase, listDatabases, updateDatabase, listFunctions, listTriggers } from '../api/database';
import { createTable, dropTable, getTable, listTables, updateTable } from '../api/table';
import { createView, dropView, listViews } from '../api/views';
import { createIndex, dropIndex as dropIndexApi, listIndexes } from '../api/indexes';
import { deleteRow, insertRow, pageRows, updateRow } from '../api/data';
import {
  createSavedQuery,
  deleteSavedQuery,
  executeSql,
  listSavedQueries,
  updateSavedQuery,
  type SavedQueryVO,
  type SqlExecuteRequest,
  type SqlExecuteResponse
} from '../api/sql';
import { connectionStore, setConnection } from '../stores/connectionStore';
import { schemaStore, selectDatabase, selectTable, folderState } from '../stores/schemaStore';
import FolderRow from '../components/tree/FolderRow.vue';
import SqlEditor from '../components/sql/SqlEditor.vue';
import SqlHistoryPanel from '../components/sql/SqlHistoryPanel.vue';
import SqlResultPanel from '../components/sql/SqlResultPanel.vue';
import ErDiagramView from '../components/er/ErDiagramView.vue';
import type { ColumnDefinition, ColumnVO, CreateTableRequest, TableOperation } from '../types/table';
import { TableOperationType } from '../types/table';
import type { RowData } from '../types/data';

type ToastKind = 'success' | 'error' | 'info';
type ConfirmVariant = 'danger' | 'default';
type ObjectFolder = 'tables' | 'views' | 'functions' | 'queries';
type BrowserObjectKind = 'table' | 'view' | 'function' | 'trigger' | 'query';
type ObjectEditorKind = 'view' | 'function' | 'query';
type ObjectEditorMode = 'create' | 'edit';
type BrowserObjectRow = {
  id?: number;
  name: string;
  type: string;
  description: string;
  meta: string;
  time: string;
  kind: BrowserObjectKind;
  sqlText?: string;
};
type ObjectEditorTab = {
  id: string;
  kind: ObjectEditorKind;
  mode: ObjectEditorMode;
  savedQueryId?: number;
  name: string;
  definitionSql: string;
  querySql: string;
  initialName: string;
  initialDefinitionSql: string;
  initialQuerySql: string;
  result: SqlExecuteResponse | null;
  executing: boolean;
};
type SqlEditorExpose = {
  getExecutableSql: () => string;
};

const browserObjectIcons: Record<BrowserObjectKind, Component> = {
  table: Table2,
  view: Braces,
  function: FileCode,
  trigger: Zap,
  query: Code
};

const router = useRouter();
const route = useRoute();
const loading = ref(false);
const activeWorkbench = ref<'objects' | 'sql'>('objects');
const activeObjectTab = ref<'objects' | 'table' | 'editor'>('objects');
const tableDisplayMode = ref<'list' | 'er'>('list');
const activeTab = ref<'structure' | 'data' | 'indexes'>('structure');
const activeObjectFolder = ref<ObjectFolder>('tables');
const openedTableNames = ref<string[]>([]);
const openedObjectEditors = ref<ObjectEditorTab[]>([]);
const activeEditorId = ref('');
const selectedObjectName = ref('');
const selectedObjectKind = ref<BrowserObjectKind | ''>('');
const databaseDialog = ref(false);
const databaseDialogMode = ref<'create' | 'edit'>('create');
const tableDialog = ref(false);
const tableDialogMode = ref<'create' | 'modify'>('create');
const modifyDialog = ref(false);
const rowDialog = ref(false);
const rowDialogMode = ref<'create' | 'edit'>('create');
const editingRow = ref<RowData | null>(null);

const viewDialog = ref(false);
const viewDialogMode = ref<'create' | 'edit'>('create');
const viewForm = reactive({ viewName: '', viewDefinition: '', comment: '' });

const indexDialog = ref(false);
const indexDialogMode = ref<'create' | 'edit'>('create');
const editingIndexName = ref('');
const indexForm = reactive({ indexName: '', indexType: 'INDEX', unique: false, columnNames: [] as string[] });

const activeSubTab = ref<'tables' | 'views'>('tables');
const currentView = ref<string>('');
const currentIndexes = ref<import('../types/index').IndexVO[]>([]);
const sqlInput = ref('');
const sqlResult = ref<SqlExecuteResponse | null>(null);
const sqlExecuting = ref(false);
const showSqlHistory = ref(!window.matchMedia('(max-width: 768px)').matches);
const sqlWorkbenchEditorRef = ref<SqlEditorExpose | null>(null);
const activeEditorQueryRef = ref<SqlEditorExpose | null>(null);

function toggleFolder(dbName: string, folder: ObjectFolder) {
  if (!folderState[dbName]) {
    folderState[dbName] = { tables: false, views: false, functions: false, queries: false };
  }
  folderState[dbName][folder] = !folderState[dbName][folder];
}

async function loadDatabaseObjects() {
  if (!connection.value || !schemaStore.currentDatabase) return;
  const db = schemaStore.currentDatabase;
  const cid = connection.value.connectionId;
  try {
    const [functions, triggers, savedQueries] = await Promise.all([
      listFunctions(cid, db),
      listTriggers(cid, db),
      listSavedQueries(cid, db)
    ]);
    schemaStore.functions = functions;
    schemaStore.triggers = triggers;
    schemaStore.savedQueries = savedQueries;
  } catch {
    // Silently fail for unsupported object types
  }
}

const toast = reactive({
  show: false,
  kind: 'info' as ToastKind,
  title: '',
  message: ''
});
const toastKey = ref(0);

const namePromptDialog = reactive({
  open: false,
  title: '',
  label: '',
  placeholder: '',
  value: '',
  resolver: null as ((value: string | null) => void) | null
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

const modifyForm = reactive({
  tableName: '',
  comment: '',
  columns: [] as ColumnDefinition[]
});

const typeOptions = ['int', 'bigint', 'decimal', 'double', 'varchar', 'char', 'text', 'longtext', 'date', 'datetime', 'timestamp', 'time', 'boolean'];
const connection = computed(() => connectionStore.connection);
const databaseConsoleName = computed(() => {
  if (connection.value?.dbType === 'DM') return 'Dameng Console';
  if (connection.value?.dbType === 'SQL_SERVER') return 'SQL Server Console';
  return 'MySQL Console';
});
const hasFeature = (feature: string) => Boolean(connection.value?.supportedFeatures?.includes(feature));
const primaryKey = computed(() => schemaStore.tableDetail?.columns.find((column) => column.primaryKey)?.name || '');
const hasPrimaryKey = computed(() => Boolean(primaryKey.value));

const currentObjectLabel = computed(() => schemaStore.currentTable || selectedObjectName.value || schemaStore.currentDatabase || '未选择');
const tableRows = computed(() => schemaStore.rows.records);
const sqlConnectionLabel = computed(() => {
  if (!connection.value) return '未连接';
  return `${connection.value.host}:${connection.value.port}/${schemaStore.currentDatabase || '未选择库'}`;
});
const objectFolderLabels: Record<ObjectFolder, string> = {
  tables: '表',
  views: '视图',
  functions: '函数',
  queries: '查询'
};
const objectEditorLabels: Record<ObjectEditorKind, string> = {
  view: '视图',
  function: '函数',
  query: '查询'
};
const activeObjectLabel = computed(() => objectFolderLabels[activeObjectFolder.value]);
const activeObjectEditor = computed(() => openedObjectEditors.value.find((editor) => editor.id === activeEditorId.value) || null);
const activeObjectDescription = computed(() => {
  const databaseName = schemaStore.currentDatabase;
  if (activeObjectFolder.value === 'tables') {
    return `${databaseName} 的对象列表，双击表可打开表页签`;
  }
  if (activeObjectFolder.value === 'views') {
    return `${databaseName} 的视图列表，可创建新的数据库视图`;
  }
  if (activeObjectFolder.value === 'queries') {
    return `${databaseName} 的查询入口，可创建新的 SQL 查询`;
  }
  return `${databaseName} 的函数列表`;
});
const selectedTableObject = computed(() => {
  if (activeObjectFolder.value !== 'tables') return '';
  return selectedObjectKind.value === 'table' ? selectedObjectName.value : '';
});
const selectedViewObject = computed(() => {
  if (activeObjectFolder.value !== 'views') return '';
  return selectedObjectKind.value === 'view' ? selectedObjectName.value : '';
});
const selectedFunctionObject = computed(() => {
  if (activeObjectFolder.value !== 'functions') return '';
  return selectedObjectKind.value === 'function' ? selectedObjectName.value : '';
});
const tableFolderItems = computed(() => [
  ...schemaStore.tables.map((table) => ({
    ...table,
    displayName: table.name,
    kind: 'table'
  })),
  ...schemaStore.triggers.map((trigger) => {
    const name = objectName(trigger);
    const tableName = triggerTableName(trigger);
    return {
      name,
      displayName: tableName ? `${name}（${tableName}）` : name,
      kind: 'trigger'
    };
  }).filter((trigger) => trigger.name)
]);
const tableFolderCount = computed(() => schemaStore.tables.length + schemaStore.triggers.length);
const browserObjectRows = computed<BrowserObjectRow[]>(() => {
  if (!schemaStore.currentDatabase) return [];

  if (activeObjectFolder.value === 'tables') {
    const tableRows = schemaStore.tables.map((table) => ({
      name: table.name,
      type: '表',
      description: table.comment || '-',
      meta: `${table.rowsCount ?? 0} 行`,
      time: table.updateTime || table.createTime || '-',
      kind: 'table' as const
    }));
    const triggerRows = schemaStore.triggers.map((trigger) => {
      const name = objectName(trigger);
      const tableName = triggerTableName(trigger);
      return {
        name,
        type: '触发器',
        description: String(trigger.definition ?? trigger.ACTION_STATEMENT ?? '-'),
        meta: [trigger.timing, trigger.event].filter(Boolean).join(' ') || (tableName ? `表：${tableName}` : '-'),
        time: tableName ? `所属表：${tableName}` : '-',
        kind: 'trigger' as const
      };
    }).filter((trigger) => trigger.name);
    return [...tableRows, ...triggerRows];
  }

  if (activeObjectFolder.value === 'views') {
    return schemaStore.views.map((view) => ({
      name: view.name,
      type: '视图',
      description: view.comment || view.definition || '-',
      meta: view.characterSetName || '-',
      time: '-',
      kind: 'view' as const
    }));
  }

  if (activeObjectFolder.value === 'queries') {
    return schemaStore.savedQueries.map((query) => ({
      id: query.id,
      name: query.name,
      type: '查询',
      description: query.sqlText,
      meta: query.databaseName,
      time: formatDateTime(query.updatedAt),
      kind: 'query' as const,
      sqlText: query.sqlText
    }));
  }

  return schemaStore.functions.map((item) => {
    const name = objectName(item);
    return {
      name,
      type: '函数',
      description: String(item.definition ?? item.ROUTINE_DEFINITION ?? '-'),
      meta: '-',
      time: '-',
      kind: 'function' as const
    };
  }).filter((item) => item.name);
});

function objectName(item: Record<string, unknown>) {
  return String(item.name ?? item.NAME ?? item.ROUTINE_NAME ?? item.TRIGGER_NAME ?? '');
}

function formatDateTime(value: string) {
  if (!value) return '-';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return value;
  return date.toLocaleString('zh-CN', {
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit'
  });
}

function triggerTableName(item: Record<string, unknown>) {
  return String(item.tableName ?? item.TABLE_NAME ?? item.EVENT_OBJECT_TABLE ?? '');
}

function quoteName(name: string) {
  if (connection.value?.dbType === 'DM') {
    return `"${name.toUpperCase().replace(/"/g, '""')}"`;
  }
  if (connection.value?.dbType === 'SQL_SERVER') {
    return `[${name.replace(/]/g, ']]')}]`;
  }
  return `\`${name.replace(/`/g, '``')}\``;
}

function qualifiedName(name: string) {
  return schemaStore.currentDatabase ? `${quoteName(schemaStore.currentDatabase)}.${quoteName(name)}` : quoteName(name);
}

function viewSelectTemplate(viewName = 'view_name') {
  const tableName = schemaStore.tables[0]?.name || 'table_name';
  return `SELECT\n  *\nFROM ${qualifiedName(tableName)}\nWHERE 1 = 1;`;
}

function viewQueryTemplate(viewName: string) {
  const name = viewName || 'view_name';
  return `SELECT *\nFROM ${qualifiedName(name)}\nLIMIT 100;`;
}

function functionDefinitionTemplate(functionName = 'function_name') {
  if (connection.value?.dbType === 'DM') {
    return `CREATE OR REPLACE FUNCTION ${qualifiedName(functionName)}(input_value INT)\nRETURN INT\nAS\nBEGIN\n  RETURN input_value;\nEND;`;
  }
  if (connection.value?.dbType === 'SQL_SERVER') {
    return `CREATE OR ALTER FUNCTION ${qualifiedName(functionName)}(@input_value INT)\nRETURNS INT\nAS\nBEGIN\n  RETURN @input_value;\nEND;`;
  }
  return `DELIMITER $$\n\nCREATE FUNCTION ${qualifiedName(functionName)}(input_value INT)\nRETURNS INT\nDETERMINISTIC\nREADS SQL DATA\nBEGIN\n  RETURN input_value;\nEND$$\n\nDELIMITER ;`;
}

function functionTestTemplate(functionName = 'function_name') {
  return `SELECT ${qualifiedName(functionName)}(1) AS result;`;
}

function queryTemplate() {
  const tableName = schemaStore.currentTable || schemaStore.tables[0]?.name || 'table_name';
  return `SELECT *\nFROM ${qualifiedName(tableName)}\nLIMIT 100;`;
}

function normalizeViewDefinition(sql: string) {
  const statement = sql.trim().replace(/;+\s*$/, '');
  const createViewMatch = statement.match(/^\s*CREATE\s+(?:OR\s+REPLACE\s+)?VIEW\s+[\s\S]+?\s+AS\s+([\s\S]+)$/i);
  return (createViewMatch?.[1] || statement).trim().replace(/;+\s*$/, '');
}

function inferViewNameFromSql(sql: string) {
  const match = sql.match(/^\s*CREATE\s+(?:OR\s+REPLACE\s+)?VIEW\s+(?:`[^`]+`\.)?`?([A-Za-z0-9_$]+)`?\s+AS\s+/i);
  return match?.[1] || '';
}

function inferFunctionNameFromSql(sql: string) {
  const match = sql.match(/CREATE\s+(?:OR\s+REPLACE\s+)?FUNCTION\s+(?:`[^`]+`\.)?`?([A-Za-z0-9_$]+)`?\s*\(/i);
  return match?.[1] || '';
}

async function ensureObjectEditorName(editor: ObjectEditorTab) {
  const currentName = editor.name.trim();
  if (currentName) return currentName;

  const inferredName = editor.kind === 'view'
    ? inferViewNameFromSql(editor.definitionSql)
    : editor.kind === 'function'
      ? inferFunctionNameFromSql(editor.definitionSql)
      : '';
  if (inferredName) {
    editor.name = inferredName;
    return inferredName;
  }

  const label = `${objectEditorLabels[editor.kind]}名称`;
  const name = await askForObjectName({
    title: `保存${objectEditorLabels[editor.kind]}`,
    label,
    placeholder: editor.kind === 'query' ? 'sql01' : editor.kind === 'view' ? 'view_name' : 'function_name'
  });
  if (name) {
    editor.name = name;
  }
  return name || '';
}

let toastTimer: number | undefined;

function showToast(kind: ToastKind, title: string, message = '') {
  window.clearTimeout(toastTimer);
  toast.show = true;
  toast.kind = kind;
  toast.title = title;
  toast.message = message;
  toastKey.value++;
  toastTimer = window.setTimeout(() => {
    toast.show = false;
  }, 3600);
}

function buildDefaultSql() {
  if (schemaStore.currentDatabase && schemaStore.currentTable) {
    return `SELECT * FROM \`${schemaStore.currentDatabase}\`.\`${schemaStore.currentTable}\` LIMIT 20;`;
  }
  if (schemaStore.currentDatabase) {
    return `SELECT * FROM \`${schemaStore.currentDatabase}\`.\`table_name\` LIMIT 20;`;
  }
  return 'SELECT 1;';
}

function failedSqlResult(message: string, elapsedMs = 0): SqlExecuteResponse {
  return {
    success: false,
    error: message,
    affectedRows: 0,
    elapsedMs,
    columns: [],
    rows: [],
    totalRows: 0,
    page: 1,
    pageSize: 100
  };
}

function openSqlWorkbench() {
  activeWorkbench.value = 'sql';
  if (!sqlInput.value.trim()) {
    sqlInput.value = buildDefaultSql();
  }
}

function loadSqlFromHistory(sql: string) {
  sqlInput.value = sql;
}

async function executeWorkbenchSql(sql?: string) {
  if (!connection.value) return;
  const statement = (sql ?? sqlWorkbenchEditorRef.value?.getExecutableSql() ?? sqlInput.value).trim();
  if (!statement) return;
  sqlExecuting.value = true;
  const startedAt = performance.now();
  try {
    const request: SqlExecuteRequest = {
      sql: statement,
      databaseName: schemaStore.currentDatabase || undefined
    };
    sqlResult.value = await executeSql(connection.value.connectionId, request);
    if (sqlResult.value.success) {
      showToast('success', 'SQL 执行成功', `返回 ${sqlResult.value.rows?.length || 0} 行，耗时 ${sqlResult.value.elapsedMs}ms`);
    } else {
      showToast('error', 'SQL 执行失败', sqlResult.value.error || '请检查 SQL 语句');
    }
  } catch (error) {
    const message = (error as Error).message || 'SQL 执行失败';
    sqlResult.value = failedSqlResult(message, Math.round(performance.now() - startedAt));
    showToast('error', 'SQL 执行失败', (error as Error).message);
  } finally {
    sqlExecuting.value = false;
  }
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

function askForObjectName(options: { title: string; label: string; placeholder: string; value?: string }) {
  namePromptDialog.open = true;
  namePromptDialog.title = options.title;
  namePromptDialog.label = options.label;
  namePromptDialog.placeholder = options.placeholder;
  namePromptDialog.value = options.value || '';
  return new Promise<string | null>((resolve) => {
    namePromptDialog.resolver = resolve;
  });
}

function resolveNamePrompt(saved: boolean) {
  const value = namePromptDialog.value.trim();
  namePromptDialog.open = false;
  namePromptDialog.resolver?.(saved && value ? value : null);
  namePromptDialog.resolver = null;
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

function parseColumnSizing(columnType: string) {
  const match = columnType.match(/\((\d+)(?:\s*,\s*(\d+))?\)/);
  if (!match) {
    return { length: null, precision: null, scale: null };
  }
  const first = Number(match[1]);
  const second = match[2] == null ? null : Number(match[2]);
  return {
    length: second == null ? first : null,
    precision: second == null ? null : first,
    scale: second
  };
}

function normalizeNullable(column: ColumnDefinition) {
  return !column.primaryKey && !column.autoIncrement && column.nullable;
}

function normalizeDefaultValue(value: string | null | undefined) {
  return value == null || value === '' ? null : String(value);
}

function resetTableForm() {
  tableForm.tableName = '';
  tableForm.comment = '';
  tableForm.columns = [newColumn()];
}

function openModifyDialog() {
  if (!schemaStore.currentTable || !schemaStore.tableDetail) return;
  modifyForm.tableName = schemaStore.currentTable;
  modifyForm.comment = schemaStore.tableDetail.comment || '';
  modifyForm.columns = schemaStore.tableDetail.columns.map(col => {
    const sizing = parseColumnSizing(col.columnType || '');
    return {
      name: col.name,
      dataType: col.dataType,
      length: sizing.length,
      precision: sizing.precision,
      scale: sizing.scale,
      primaryKey: col.primaryKey,
      autoIncrement: col.autoIncrement,
      nullable: col.nullable,
      defaultValue: col.defaultValue ?? null,
      comment: col.comment || ''
    };
  });
  modifyDialog.value = true;
}

function resetModifyForm() {
  modifyForm.tableName = '';
  modifyForm.comment = '';
  modifyForm.columns = [newColumn()];
}

function addModifyColumn() {
  modifyForm.columns.push(newColumn());
}

function removeModifyColumn(index: number) {
  if (modifyForm.columns.length > 1) {
    modifyForm.columns.splice(index, 1);
  }
}

function buildModifyOperations(): TableOperation[] {
  const operations: TableOperation[] = [];
  const current = schemaStore.tableDetail?.columns || [];
  const currentMap = new Map(current.map(c => [c.name, c]));
  const newMap = new Map(modifyForm.columns.filter(c => c.name).map(c => [c.name, c]));

  // Detect renamed tables
  const oldTableName = schemaStore.currentTable || '';

  // Set comment if changed
  const oldComment = schemaStore.tableDetail?.comment || '';
  if (modifyForm.comment !== oldComment) {
    operations.push({ type: TableOperationType.SET_COMMENT, column: { comment: modifyForm.comment, name: '' } as ColumnDefinition });
  }

  // Detect added columns
  for (const col of modifyForm.columns) {
    if (!col.name) continue;
    if (!currentMap.has(col.name)) {
      operations.push({ type: TableOperationType.ADD_COLUMN, column: JSON.parse(JSON.stringify(col)) });
    }
  }

  // Detect dropped columns
  for (const col of current) {
    if (!newMap.has(col.name)) {
      operations.push({ type: TableOperationType.DROP_COLUMN, column: { name: col.name, dataType: '', length: null, precision: null, scale: null, primaryKey: false, autoIncrement: false, nullable: true, defaultValue: null, comment: '' } });
    }
  }

  // Detect modified columns
  for (const col of modifyForm.columns) {
    if (!col.name || !currentMap.has(col.name)) continue;
    const oldCol = currentMap.get(col.name)!;
    const oldSizing = parseColumnSizing(oldCol.columnType || '');
    const changed =
      col.dataType !== oldCol.dataType ||
      (col.length ?? null) !== oldSizing.length ||
      (col.precision ?? null) !== oldSizing.precision ||
      (col.scale ?? null) !== oldSizing.scale ||
      col.primaryKey !== oldCol.primaryKey ||
      col.autoIncrement !== oldCol.autoIncrement ||
      normalizeNullable(col) !== oldCol.nullable ||
      normalizeDefaultValue(col.defaultValue) !== normalizeDefaultValue(oldCol.defaultValue) ||
      col.comment !== (oldCol.comment || '');
    if (changed) {
      operations.push({ type: TableOperationType.MODIFY_COLUMN, column: JSON.parse(JSON.stringify(col)) });
    }
  }

  // Rename table
  if (modifyForm.tableName && modifyForm.tableName !== oldTableName) {
    operations.push({ type: TableOperationType.RENAME_TABLE, column: { name: modifyForm.tableName, dataType: '', length: null, precision: null, scale: null, primaryKey: false, autoIncrement: false, nullable: true, defaultValue: null, comment: '' } });
  }

  return operations;
}

async function submitModify() {
  if (!connection.value || !schemaStore.currentDatabase || !schemaStore.currentTable) return;

  const operations = buildModifyOperations();
  if (operations.length === 0) {
    showToast('info', '未检测到变更');
    return;
  }

  const confirmed = await askConfirm({
    title: '修改表结构',
    description: `确认保存 ${schemaStore.currentTable} 的表结构变更？字段、表名或备注修改会立即写入数据库。`,
    confirmText: '确认保存',
    variant: 'default'
  });
  if (!confirmed) return;

  return guarded(async () => {
    await updateTable(connection.value!.connectionId, schemaStore.currentDatabase, schemaStore.currentTable, {
      operations,
      confirm: true
    });
    modifyDialog.value = false;
    // Refresh table list and detail
    const oldTableName = schemaStore.currentTable;
    const nextTableName = modifyForm.tableName || schemaStore.currentTable;
    schemaStore.tables = await listTables(connection.value!.connectionId, schemaStore.currentDatabase);
    schemaStore.tableDetail = await getTable(connection.value!.connectionId, schemaStore.currentDatabase, nextTableName);
    schemaStore.currentTable = nextTableName;
    const tabIndex = openedTableNames.value.indexOf(oldTableName);
    if (tabIndex >= 0) {
      openedTableNames.value.splice(tabIndex, 1, nextTableName);
    } else if (!openedTableNames.value.includes(nextTableName)) {
      openedTableNames.value.push(nextTableName);
    }
  }, '表结构已更新');
}

function setRowForm(row?: RowData | null) {
  Object.keys(rowForm).forEach((key) => delete rowForm[key]);
  for (const column of schemaStore.tableDetail?.columns || []) {
    if (rowDialogMode.value === 'create' && column.autoIncrement) continue;
    const value = row?.[column.name];
    rowForm[column.name] = value == null ? '' : String(value);
  }
}

function normalizeRowValue(column: ColumnVO, value: unknown) {
  if (value == null) return null;
  if (typeof value !== 'string') return value;
  const trimmed = value.trim();
  if (trimmed === '') return null;

  const type = column.dataType.toLowerCase();
  if (['int', 'integer', 'bigint', 'smallint', 'mediumint', 'tinyint', 'decimal', 'double', 'float'].includes(type)) {
    const numericValue = Number(trimmed);
    return Number.isFinite(numericValue) ? numericValue : trimmed;
  }
  if (['bool', 'boolean'].includes(type)) {
    if (['1', 'true', 'yes'].includes(trimmed.toLowerCase())) return true;
    if (['0', 'false', 'no'].includes(trimmed.toLowerCase())) return false;
  }
  return value;
}

function buildRowPayload(mode: 'create' | 'edit') {
  const payload: RowData = {};
  for (const column of schemaStore.tableDetail?.columns || []) {
    if (mode === 'create' && column.autoIncrement) continue;
    const rawValue = rowForm[column.name];
    if (mode === 'create' && rawValue === '' && (column.nullable || column.defaultValue != null)) {
      continue;
    }
    payload[column.name] = normalizeRowValue(column, rawValue);
  }
  return payload;
}

async function guarded(action: () => Promise<void>, success?: string) {
  loading.value = true;
  try {
    await action();
    if (success) showToast('success', success);
    return true;
  } catch (error) {
    showToast('error', '操作失败', (error as Error).message);
    return false;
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
      schemaStore.views = await listViews(connection.value!.connectionId, schemaStore.currentDatabase);
      await loadDatabaseObjects();
    }
  });
}

async function chooseDatabase(databaseName: string) {
  if (!connection.value) return;
  if (schemaStore.currentDatabase === databaseName) {
    selectDatabase('');
    currentView.value = '';
    currentIndexes.value = [];
    openedTableNames.value = [];
    openedObjectEditors.value = [];
    activeEditorId.value = '';
    selectedObjectName.value = '';
    selectedObjectKind.value = '';
    activeObjectTab.value = 'objects';
    tableDisplayMode.value = 'list';
    return;
  }
  await guarded(async () => {
    selectDatabase(databaseName);
    openedTableNames.value = [];
    openedObjectEditors.value = [];
    activeEditorId.value = '';
    selectedObjectName.value = '';
    selectedObjectKind.value = '';
    activeObjectTab.value = 'objects';
    activeObjectFolder.value = 'tables';
    tableDisplayMode.value = 'list';
    schemaStore.tables = await listTables(connection.value!.connectionId, databaseName);
    schemaStore.views = await listViews(connection.value!.connectionId, databaseName);
    await loadDatabaseObjects();
    if (!folderState[databaseName]) {
      folderState[databaseName] = { tables: false, views: false, functions: false, queries: false };
    }
    folderState[databaseName].tables = true;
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
    currentIndexes.value = [];
  });
}

function showObjectFolder(folder: ObjectFolder) {
  activeWorkbench.value = 'objects';
  activeObjectTab.value = 'objects';
  activeObjectFolder.value = folder;
  selectedObjectName.value = '';
  selectedObjectKind.value = '';
  if (folder !== 'tables') {
    tableDisplayMode.value = 'list';
  }
}

function selectObject(name: string, kind?: BrowserObjectKind) {
  const resolvedKind = kind || (activeObjectFolder.value === 'tables' && schemaStore.tables.some((table) => table.name === name) ? 'table' : activeObjectFolder.value.slice(0, -1)) as BrowserObjectKind;
  selectedObjectName.value = name;
  selectedObjectKind.value = resolvedKind;
  currentView.value = resolvedKind === 'view' ? name : '';
}

function selectTableFromDiagram(tableName: string) {
  selectObject(tableName, 'table');
}

async function openTableFromDiagram(tableName: string) {
  showObjectFolder('tables');
  selectObject(tableName, 'table');
  await openTableObject(tableName);
}

function editorTitle(editor: ObjectEditorTab) {
  const name = editor.name || (editor.mode === 'create' ? `新建${objectEditorLabels[editor.kind]}` : objectEditorLabels[editor.kind]);
  return `${name} @ ${schemaStore.currentDatabase} (local) - ${objectEditorLabels[editor.kind]}`;
}

function buildObjectEditor(kind: ObjectEditorKind, mode: ObjectEditorMode, name = ''): ObjectEditorTab {
  const view = kind === 'view' && name ? schemaStore.views.find((item) => item.name === name) : undefined;
  const routine = kind === 'function' && name ? schemaStore.functions.find((item) => objectName(item) === name) : undefined;
  const savedQuery = kind === 'query' && name ? schemaStore.savedQueries.find((item) => item.name === name) : undefined;
  const id = savedQuery
    ? `query:${schemaStore.currentDatabase}:${savedQuery.id}`
    : mode === 'edit' && name
      ? `${kind}:${schemaStore.currentDatabase}:${name}`
      : `${kind}:new:${Date.now()}`;
  const baseName = savedQuery?.name || name || (kind === 'query' ? `查询 ${openedObjectEditors.value.filter((item) => item.kind === 'query').length + 1}` : '');

  if (kind === 'view') {
    return {
      id,
      kind,
      mode,
      name,
      definitionSql: view?.definition || viewSelectTemplate(name),
      querySql: viewQueryTemplate(name || 'view_name'),
      initialName: name,
      initialDefinitionSql: view?.definition || viewSelectTemplate(name),
      initialQuerySql: viewQueryTemplate(name || 'view_name'),
      result: null,
      executing: false
    };
  }

  if (kind === 'function') {
    const functionName = name || 'function_name';
    return {
      id,
      kind,
      mode,
      name,
      definitionSql: String(routine?.definition ?? routine?.ROUTINE_DEFINITION ?? functionDefinitionTemplate(functionName)),
      querySql: functionTestTemplate(functionName),
      initialName: name,
      initialDefinitionSql: String(routine?.definition ?? routine?.ROUTINE_DEFINITION ?? functionDefinitionTemplate(functionName)),
      initialQuerySql: functionTestTemplate(functionName),
      result: null,
      executing: false
    };
  }

  return {
    id,
    kind,
    mode: savedQuery ? 'edit' : mode,
    savedQueryId: savedQuery?.id,
    name: savedQuery ? baseName : name,
    definitionSql: '',
    querySql: savedQuery?.sqlText || queryTemplate(),
    initialName: savedQuery ? baseName : name,
    initialDefinitionSql: '',
    initialQuerySql: savedQuery?.sqlText || queryTemplate(),
    result: null,
    executing: false
  };
}

function openObjectEditor(kind: ObjectEditorKind, options: { mode?: ObjectEditorMode; name?: string } = {}) {
  const mode = options.mode || (options.name ? 'edit' : 'create');
  const name = options.name || '';
  const savedQuery = kind === 'query' && name ? schemaStore.savedQueries.find((item) => item.name === name) : undefined;
  const existingId = savedQuery
    ? `query:${schemaStore.currentDatabase}:${savedQuery.id}`
    : mode === 'edit' && name
      ? `${kind}:${schemaStore.currentDatabase}:${name}`
      : '';
  let editor = existingId ? openedObjectEditors.value.find((item) => item.id === existingId) : null;
  if (!editor) {
    editor = buildObjectEditor(kind, mode, name);
    openedObjectEditors.value.push(editor);
  }
  activeWorkbench.value = 'objects';
  activeObjectTab.value = 'editor';
  activeEditorId.value = editor.id;
}

function openSavedQueryEditor(query: SavedQueryVO) {
  const editorId = `query:${schemaStore.currentDatabase}:${query.id}`;
  let editor = openedObjectEditors.value.find((item) => item.id === editorId);
  if (!editor) {
    editor = {
      id: editorId,
      kind: 'query',
      mode: 'edit',
      savedQueryId: query.id,
      name: query.name,
      definitionSql: '',
      querySql: query.sqlText,
      initialName: query.name,
      initialDefinitionSql: '',
      initialQuerySql: query.sqlText,
      result: null,
      executing: false
    };
    openedObjectEditors.value.push(editor);
  }
  activeWorkbench.value = 'objects';
  activeObjectTab.value = 'editor';
  activeEditorId.value = editor.id;
}

function activateObjectEditor(editorId: string) {
  if (!openedObjectEditors.value.some((editor) => editor.id === editorId)) return;
  activeWorkbench.value = 'objects';
  activeObjectTab.value = 'editor';
  activeEditorId.value = editorId;
}

function isObjectEditorDirty(editor: ObjectEditorTab) {
  return editor.name !== editor.initialName
    || editor.definitionSql !== editor.initialDefinitionSql
    || editor.querySql !== editor.initialQuerySql;
}

function markObjectEditorSaved(editor: ObjectEditorTab) {
  editor.initialName = editor.name;
  editor.initialDefinitionSql = editor.definitionSql;
  editor.initialQuerySql = editor.querySql;
}

async function closeObjectEditor(editorId: string, force = false) {
  const editor = openedObjectEditors.value.find((item) => item.id === editorId);
  if (!editor) return;
  if (!force && isObjectEditorDirty(editor)) {
    const shouldSave = await askConfirm({
      title: '保存更改',
      description: `${objectEditorLabels[editor.kind]}尚未保存，是否先保存再关闭？`,
      confirmText: '保存',
      variant: 'default'
    });
    if (shouldSave) {
      const saved = await submitObjectEditor(editor);
      if (!saved) return;
    }
  }
  const closingActive = activeEditorId.value === editorId;
  const closedIndex = openedObjectEditors.value.findIndex((editor) => editor.id === editorId);
  openedObjectEditors.value = openedObjectEditors.value.filter((editor) => editor.id !== editorId);
  if (!closingActive) return;
  const nextEditor = openedObjectEditors.value[Math.max(0, closedIndex - 1)] || openedObjectEditors.value[0];
  if (nextEditor) {
    activeEditorId.value = nextEditor.id;
    activeObjectTab.value = 'editor';
    return;
  }
  activeEditorId.value = '';
  activeObjectTab.value = 'objects';
}

function handleObjectDoubleClick(object: BrowserObjectRow) {
  if (object.kind === 'table') {
    void openTableObject(object.name);
    return;
  }
  if (object.kind === 'view' || object.kind === 'function') {
    openObjectEditor(object.kind, { mode: 'edit', name: object.name });
    return;
  }
  if (object.kind === 'query') {
    const query = schemaStore.savedQueries.find((item) => item.id === object.id);
    if (query) {
      openSavedQueryEditor(query);
    }
  }
}

async function executeEditorQuery(editor: ObjectEditorTab, sql?: string) {
  if (!connection.value) return;
  const statement = (sql ?? activeEditorQueryRef.value?.getExecutableSql() ?? editor.querySql).trim();
  if (!statement) return;
  editor.executing = true;
  const startedAt = performance.now();
  try {
    const request: SqlExecuteRequest = {
      sql: statement,
      databaseName: schemaStore.currentDatabase || undefined
    };
    editor.result = await executeSql(connection.value.connectionId, request);
    if (editor.result.success) {
      showToast('success', 'SQL 执行成功', `返回 ${editor.result.rows?.length || 0} 行，耗时 ${editor.result.elapsedMs}ms`);
    } else {
      showToast('error', 'SQL 执行失败', editor.result.error || '请检查 SQL 语句');
    }
  } catch (error) {
    const message = (error as Error).message || 'SQL 执行失败';
    editor.result = failedSqlResult(message, Math.round(performance.now() - startedAt));
    showToast('error', 'SQL 执行失败', (error as Error).message);
  } finally {
    editor.executing = false;
  }
}

function runEditorQuery(editor: ObjectEditorTab, sql: string) {
  void executeEditorQuery(editor, sql);
}

function runActiveEditorQuery(sql: string) {
  if (!activeObjectEditor.value) return;
  runEditorQuery(activeObjectEditor.value, sql);
}

async function submitObjectEditor(editor: ObjectEditorTab) {
  if (!connection.value || !schemaStore.currentDatabase) return false;
  if (editor.kind === 'query') {
    return saveQueryEditor(editor);
  }
  if (editor.kind === 'function') {
    return saveFunctionEditor(editor);
  }
  if (editor.kind !== 'view') return false;
  const viewName = await ensureObjectEditorName(editor);
  const viewDefinition = normalizeViewDefinition(editor.definitionSql);
  if (!viewName || !viewDefinition) {
    showToast('error', '创建视图失败', '请填写视图名和 SELECT 定义语句');
    return false;
  }
  if (editor.mode === 'edit') {
    const confirmed = await askConfirm({
      title: '保存视图',
      description: `确认覆盖保存视图 ${editor.initialName || viewName}？系统会先删除旧视图再创建新视图。`,
      confirmText: '确认保存',
      variant: 'default'
    });
    if (!confirmed) return false;
  }
  const successMessage = editor.mode === 'create' ? '视图已创建' : '视图已保存';
  return guarded(async () => {
    if (editor.mode === 'edit') {
      await dropView(connection.value!.connectionId, schemaStore.currentDatabase, editor.initialName || viewName);
    }
    await createView(connection.value!.connectionId, schemaStore.currentDatabase, {
      viewName,
      viewDefinition,
      comment: ''
    });
    editor.name = viewName;
    editor.mode = 'edit';
    editor.id = `view:${schemaStore.currentDatabase}:${viewName}`;
    activeEditorId.value = editor.id;
    editor.querySql = viewQueryTemplate(viewName);
    schemaStore.views = await listViews(connection.value!.connectionId, schemaStore.currentDatabase);
    activeObjectFolder.value = 'views';
    markObjectEditorSaved(editor);
  }, successMessage);
}

async function saveFunctionEditor(editor: ObjectEditorTab) {
  if (!connection.value || !schemaStore.currentDatabase) return false;
  const functionName = await ensureObjectEditorName(editor);
  const functionDefinition = editor.definitionSql.trim();
  if (!functionName || !functionDefinition) {
    showToast('error', '保存函数失败', '请填写函数名称和函数定义 SQL');
    return false;
  }
  const successMessage = editor.mode === 'create' ? '函数已创建' : '函数已保存';
  return guarded(async () => {
    await createFunction(connection.value!.connectionId, schemaStore.currentDatabase, {
      functionName,
      functionDefinition
    });
    editor.name = functionName;
    editor.mode = 'edit';
    editor.id = `function:${schemaStore.currentDatabase}:${functionName}`;
    activeEditorId.value = editor.id;
    editor.querySql = functionTestTemplate(functionName);
    schemaStore.functions = await listFunctions(connection.value!.connectionId, schemaStore.currentDatabase);
    activeObjectFolder.value = 'functions';
    if (folderState[schemaStore.currentDatabase]) {
      folderState[schemaStore.currentDatabase].functions = true;
    }
    markObjectEditorSaved(editor);
  }, successMessage);
}

async function saveQueryEditor(editor: ObjectEditorTab) {
  if (!connection.value || !schemaStore.currentDatabase) return false;
  const name = await ensureObjectEditorName(editor);
  const sqlText = editor.querySql.trim();
  if (!name || !sqlText) {
    showToast('error', '保存查询失败', '请填写查询名称和 SQL 内容');
    return;
  }
  return guarded(async () => {
    const saved = editor.savedQueryId
      ? await updateSavedQuery(connection.value!.connectionId, schemaStore.currentDatabase, editor.savedQueryId, { name, sqlText })
      : await createSavedQuery(connection.value!.connectionId, schemaStore.currentDatabase, { name, sqlText });
    editor.savedQueryId = saved.id;
    editor.name = saved.name;
    editor.mode = 'edit';
    editor.id = `query:${schemaStore.currentDatabase}:${saved.id}`;
    activeEditorId.value = editor.id;
    schemaStore.savedQueries = await listSavedQueries(connection.value!.connectionId, schemaStore.currentDatabase);
    activeObjectFolder.value = 'queries';
    if (folderState[schemaStore.currentDatabase]) {
      folderState[schemaStore.currentDatabase].queries = true;
    }
    markObjectEditorSaved(editor);
  }, '查询已保存');
}

async function removeSavedQueryEditor(editor: ObjectEditorTab) {
  if (!connection.value || !schemaStore.currentDatabase || !editor.savedQueryId) return;
  const confirmed = await askConfirm({
    title: '删除查询',
    description: `确认删除保存查询 ${editor.name}？`,
    confirmText: '确认删除'
  });
  if (!confirmed) return;
  const editorId = editor.id;
  await guarded(async () => {
    await deleteSavedQuery(connection.value!.connectionId, schemaStore.currentDatabase, editor.savedQueryId!);
    schemaStore.savedQueries = await listSavedQueries(connection.value!.connectionId, schemaStore.currentDatabase);
    await closeObjectEditor(editorId, true);
  }, '查询已删除');
}

async function openTableObject(tableName: string) {
  if (activeObjectFolder.value !== 'tables') return;
  if (!openedTableNames.value.includes(tableName)) {
    openedTableNames.value.push(tableName);
  }
  await activateTableTab(tableName);
}

async function activateTableTab(tableName: string) {
  if (!openedTableNames.value.includes(tableName)) return;
  await chooseTable(tableName);
  activeObjectTab.value = 'table';
}

async function openSelectedTable() {
  if (!selectedTableObject.value) return;
  await openTableObject(selectedTableObject.value);
}

async function modifySelectedTable() {
  if (!selectedTableObject.value) return;
  await openTableObject(selectedTableObject.value);
  openModifyDialog();
}

async function removeSelectedTable() {
  if (!selectedTableObject.value) return;
  await chooseTable(selectedTableObject.value);
  await removeTable();
}

async function closeTableObjectTab(tableName: string) {
  const closingActiveTab = schemaStore.currentTable === tableName;
  const closedIndex = openedTableNames.value.indexOf(tableName);
  openedTableNames.value = openedTableNames.value.filter((name) => name !== tableName);

  if (!closingActiveTab) return;

  currentIndexes.value = [];
  const nextTableName = openedTableNames.value[Math.max(0, closedIndex - 1)] || openedTableNames.value[0] || '';
  if (nextTableName) {
    await chooseTable(nextTableName);
    activeObjectTab.value = 'table';
    return;
  }

  activeObjectTab.value = 'objects';
  selectTable('');
  schemaStore.tableDetail = null;
}

async function loadIndexes() {
  if (!connection.value || !schemaStore.currentDatabase || !schemaStore.currentTable) return;
  currentIndexes.value = await listIndexes(connection.value!.connectionId, schemaStore.currentDatabase, schemaStore.currentTable);
}

function openDatabaseDialog(mode: 'create' | 'edit') {
  if (mode === 'create' && !hasFeature('SCHEMA_CREATE')) {
    showToast('error', '当前数据库不支持新建库');
    return;
  }
  if (mode === 'edit' && !hasFeature('SCHEMA_CREATE')) {
    showToast('error', '当前数据库不支持修改库配置');
    return;
  }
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

async function downloadDatabaseSql() {
  if (!connection.value || !schemaStore.currentDatabase) return;
  if (!hasFeature('IMPORT_EXPORT')) {
    showToast('error', '当前数据库不支持导出 SQL');
    return;
  }
  await guarded(async () => {
    await exportDatabase(connection.value!.connectionId, schemaStore.currentDatabase);
  }, 'SQL 文件已生成');
}

async function removeDatabase() {
  if (!connection.value || !schemaStore.currentDatabase) return;
  if (!hasFeature('SCHEMA_DROP')) {
    showToast('error', '当前数据库不支持删除库');
    return;
  }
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
  const removedTableName = schemaStore.currentTable;
  const confirmed = await askConfirm({
    title: '删除数据表',
    description: `确认删除数据表 ${removedTableName}？表结构和数据都会被移除。`,
    confirmText: '确认删除'
  });
  if (!confirmed) return;
  await guarded(async () => {
    await dropTable(connection.value!.connectionId, schemaStore.currentDatabase, removedTableName);
    const removedIndex = openedTableNames.value.indexOf(removedTableName);
    openedTableNames.value = openedTableNames.value.filter((name) => name !== removedTableName);
    schemaStore.tables = await listTables(connection.value!.connectionId, schemaStore.currentDatabase);
    const nextTableName = openedTableNames.value[Math.max(0, removedIndex - 1)] || openedTableNames.value[0] || '';
    if (nextTableName) {
      selectTable(nextTableName);
      schemaStore.tableDetail = await getTable(connection.value!.connectionId, schemaStore.currentDatabase, nextTableName);
      schemaStore.rows = await pageRows(connection.value!.connectionId, schemaStore.currentDatabase, nextTableName, 1, 20);
      activeObjectTab.value = 'table';
    } else {
      schemaStore.currentTable = '';
      schemaStore.tableDetail = null;
      activeObjectTab.value = 'objects';
      schemaStore.rows = { page: 1, pageSize: 20, total: 0, records: [] };
    }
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
  if (rowDialogMode.value === 'edit') {
    const confirmed = await askConfirm({
      title: '修改行数据',
      description: '确认保存这行数据的修改？该操作会立即写入数据库。',
      confirmText: '确认保存',
      variant: 'default'
    });
    if (!confirmed) return;
  }
  await guarded(async () => {
    const row = buildRowPayload(rowDialogMode.value);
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

// ─── 视图管理 ────────────────────────────────

function openViewDialog(mode: 'create' | 'edit') {
  viewDialogMode.value = mode;
  viewForm.viewName = '';
  viewForm.viewDefinition = '';
  viewForm.comment = '';
  viewDialog.value = true;
}

async function submitView() {
  if (!connection.value || !schemaStore.currentDatabase) return;
  await guarded(async () => {
    await createView(connection.value!.connectionId, schemaStore.currentDatabase, viewForm);
    viewDialog.value = false;
    schemaStore.views = await listViews(connection.value!.connectionId, schemaStore.currentDatabase);
  }, '视图已创建');
}

async function removeView(viewName: string) {
  if (!connection.value || !schemaStore.currentDatabase) return;
  const confirmed = await askConfirm({
    title: '删除视图',
    description: `确认删除视图 ${viewName}？`,
    confirmText: '确认删除'
  });
  if (!confirmed) return;
  await guarded(async () => {
    await dropView(connection.value!.connectionId, schemaStore.currentDatabase, viewName);
    const deletingActiveEditor = activeObjectEditor.value?.kind === 'view' && activeObjectEditor.value.name === viewName;
    schemaStore.views = schemaStore.views.filter(v => v.name !== viewName);
    openedObjectEditors.value = openedObjectEditors.value.filter((editor) => !(editor.kind === 'view' && editor.name === viewName));
    if (selectedObjectKind.value === 'view' && selectedObjectName.value === viewName) {
      selectedObjectName.value = '';
      selectedObjectKind.value = '';
    }
    if (deletingActiveEditor) {
      activeEditorId.value = '';
      activeObjectTab.value = 'objects';
    }
  }, '视图已删除');
}

async function removeSelectedView() {
  if (!selectedViewObject.value) return;
  await removeView(selectedViewObject.value);
}

async function removeFunction(functionName: string) {
  if (!connection.value || !schemaStore.currentDatabase) return;
  const confirmed = await askConfirm({
    title: '删除函数',
    description: `确认删除函数 ${functionName}？`,
    confirmText: '确认删除'
  });
  if (!confirmed) return;
  await guarded(async () => {
    await dropFunction(connection.value!.connectionId, schemaStore.currentDatabase, functionName);
    const deletingActiveEditor = activeObjectEditor.value?.kind === 'function' && activeObjectEditor.value.name === functionName;
    schemaStore.functions = schemaStore.functions.filter((fn) => objectName(fn) !== functionName);
    openedObjectEditors.value = openedObjectEditors.value.filter((editor) => !(editor.kind === 'function' && editor.name === functionName));
    if (selectedObjectKind.value === 'function' && selectedObjectName.value === functionName) {
      selectedObjectName.value = '';
      selectedObjectKind.value = '';
    }
    if (deletingActiveEditor) {
      activeEditorId.value = '';
      activeObjectTab.value = 'objects';
    }
  }, '函数已删除');
}

async function removeSelectedFunction() {
  if (!selectedFunctionObject.value) return;
  await removeFunction(selectedFunctionObject.value);
}

async function removeSelectedQuery(object: { id?: number; name: string }) {
  if (!connection.value || !schemaStore.currentDatabase || !object.id) return;
  const queryId = object.id;
  const confirmed = await askConfirm({
    title: '删除查询',
    description: `确认删除保存查询 ${object.name}？`,
    confirmText: '确认删除'
  });
  if (!confirmed) return;
  await guarded(async () => {
    await deleteSavedQuery(connection.value!.connectionId, schemaStore.currentDatabase, queryId);
    schemaStore.savedQueries = await listSavedQueries(connection.value!.connectionId, schemaStore.currentDatabase);
    if (selectedObjectKind.value === 'query' && selectedObjectName.value === object.name) {
      selectedObjectName.value = '';
      selectedObjectKind.value = '';
    }
    // Close editor if open
    const editorId = `query:${schemaStore.currentDatabase}:${queryId}`;
    const editorIndex = openedObjectEditors.value.findIndex((e) => e.id === editorId);
    if (editorIndex >= 0) {
      await closeObjectEditor(editorId, true);
    }
  }, '查询已删除');
}

// ─── 索引管理 ────────────────────────────────

function openIndexDialog(indexName = '') {
  if (!schemaStore.currentTable) return;
  editingIndexName.value = indexName;
  indexDialogMode.value = indexName ? 'edit' : 'create';
  if (indexName) {
    const indexRows = currentIndexes.value
      .filter((item) => item.indexName === indexName)
      .sort((a, b) => a.ordinalPosition - b.ordinalPosition);
    const first = indexRows[0];
    if (!first || first.indexType === 'PRIMARY') {
      showToast('info', '主键索引由表结构维护', '如需调整主键，请在表结构设计中修改字段主键配置。');
      return;
    }
    indexForm.indexName = first.indexName;
    indexForm.indexType = first.indexType === 'UNIQUE' ? 'UNIQUE' : first.indexType === 'FULLTEXT' ? 'FULLTEXT' : 'INDEX';
    indexForm.unique = first.indexType === 'UNIQUE' || first.unique;
    indexForm.columnNames = indexRows.map((item) => item.columnName);
  } else {
    indexForm.indexName = '';
    indexForm.indexType = 'INDEX';
    indexForm.unique = false;
    indexForm.columnNames = [];
  }
  indexDialog.value = true;
}

async function submitIndex() {
  if (!connection.value || !schemaStore.currentDatabase || !schemaStore.currentTable) return;
  const mode = indexDialogMode.value;
  const oldIndexName = editingIndexName.value;
  const payload = {
    indexName: indexForm.indexName,
    indexType: indexForm.indexType,
    unique: indexForm.indexType === 'UNIQUE',
    columnNames: [...indexForm.columnNames]
  };
  if (mode === 'edit') {
    const confirmed = await askConfirm({
      title: '保存索引',
      description: `确认保存索引 ${oldIndexName} 的变更？系统会先删除旧索引再创建新索引。`,
      confirmText: '确认保存',
      variant: 'default'
    });
    if (!confirmed) return;
  }
  await guarded(async () => {
    if (mode === 'edit' && oldIndexName) {
      await dropIndexApi(connection.value!.connectionId, schemaStore.currentDatabase, schemaStore.currentTable, oldIndexName);
    }
    await createIndex(connection.value!.connectionId, schemaStore.currentDatabase, schemaStore.currentTable, payload);
    indexDialog.value = false;
    await loadIndexes();
  }, mode === 'edit' ? '索引已保存' : '索引已创建');
}

async function removeIndex(indexName: string) {
  if (!connection.value || !schemaStore.currentDatabase || !schemaStore.currentTable) return;
  const index = currentIndexes.value.find((item) => item.indexName === indexName);
  if (index?.indexType === 'PRIMARY') {
    showToast('info', '主键索引由表结构维护', '如需调整主键，请在表结构设计中修改字段主键配置。');
    return;
  }
  const confirmed = await askConfirm({
    title: '删除索引',
    description: `确认删除索引 ${indexName}？`,
    confirmText: '确认删除'
  });
  if (!confirmed) return;
  await guarded(async () => {
    await dropIndexApi(connection.value!.connectionId, schemaStore.currentDatabase, schemaStore.currentTable, indexName);
    await loadIndexes();
  }, '索引已删除');
}

function toggleIndexColumn(columnName: string) {
  const idx = indexForm.columnNames.indexOf(columnName);
  if (idx >= 0) {
    indexForm.columnNames.splice(idx, 1);
  } else {
    indexForm.columnNames.push(columnName);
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
  if (route.query.panel === 'sql') {
    openSqlWorkbench();
  }
});

watch(() => route.query.panel, (panel) => {
  if (panel === 'sql') {
    openSqlWorkbench();
  }
});

watch(() => activeTab.value, async (val) => {
  if (val === 'indexes' && schemaStore.currentTable && !currentIndexes.value.length) {
    await loadIndexes();
  }
});
</script>

<template>
  <main class="grid min-h-dvh grid-cols-[280px_minmax(0,1fr)] bg-slate-50 max-lg:grid-cols-1">
    <aside class="sticky top-0 z-30 flex h-dvh flex-col overflow-hidden border-r border-slate-200 bg-white max-lg:static max-lg:h-auto max-lg:min-h-0 max-lg:overflow-visible max-lg:border-b max-lg:border-r-0">
      <div class="flex h-[72px] items-center gap-3 border-b border-slate-200 px-4">
        <div class="grid h-10 w-10 place-items-center rounded-lg bg-teal-50 text-teal-700">
          <Database :size="22" />
        </div>
        <div class="min-w-0">
          <p class="font-semibold text-slate-950">DBMT</p>
          <p class="truncate text-xs text-slate-500">{{ connection?.host }}:{{ connection?.port }}</p>
        </div>
      </div>

      <div class="grid grid-cols-2 gap-2 border-b border-slate-200 p-3">
        <button class="ui-button ui-button-secondary" type="button" :disabled="loading" @click="refreshDatabases">
          <RefreshCcw />
          刷新
        </button>
        <button v-if="hasFeature('SCHEMA_CREATE')" class="ui-button ui-button-primary" type="button" @click="openDatabaseDialog('create')">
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

            <div v-if="database.name === schemaStore.currentDatabase" class="ml-7 mt-1 grid gap-0.5 border-l border-slate-200 pl-2">
              <!-- 表 -->
              <FolderRow :dbName="database.name" folder="tables" :icon="Table2" label="表" :count="tableFolderCount" :items="tableFolderItems" itemKey="name" itemLabelKey="displayName" :active="activeObjectFolder === 'tables' && activeObjectTab === 'objects' && activeWorkbench === 'objects'" @open="showObjectFolder" @select="(name: string, item: Record<string, unknown>) => { showObjectFolder('tables'); selectObject(name, item.kind as BrowserObjectKind); }" />

              <!-- 视图 -->
              <FolderRow :dbName="database.name" folder="views" :icon="Braces" label="视图" :count="schemaStore.views.length" :items="schemaStore.views" itemKey="name" :active="activeObjectFolder === 'views' && activeObjectTab === 'objects' && activeWorkbench === 'objects'" @open="showObjectFolder" @select="(name: string) => { showObjectFolder('views'); selectObject(name, 'view'); }" />

              <!-- 函数 -->
              <FolderRow :dbName="database.name" folder="functions" :icon="FileCode" label="函数" :count="schemaStore.functions.length" :items="schemaStore.functions" itemKey="name" :active="activeObjectFolder === 'functions' && activeObjectTab === 'objects' && activeWorkbench === 'objects'" @open="showObjectFolder" @select="(name: string) => { showObjectFolder('functions'); selectObject(name, 'function'); }" />

              <!-- 查询 -->
              <FolderRow :dbName="database.name" folder="queries" :icon="Code" label="查询" :count="schemaStore.savedQueries.length" :items="schemaStore.savedQueries" itemKey="id" itemLabelKey="name" :active="activeObjectFolder === 'queries' && activeObjectTab === 'objects' && activeWorkbench === 'objects'" @open="showObjectFolder" @select="(_id: string, item: Record<string, unknown>) => { showObjectFolder('queries'); selectObject(String(item.name), 'query'); openSavedQueryEditor(item as unknown as SavedQueryVO); }" />
            </div>
          </div>
        </div>
      </div>
    </aside>

    <section class="flex min-h-dvh min-w-0 flex-col">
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
          <p class="mt-1 text-xs text-slate-500">{{ connection?.username }} · {{ databaseConsoleName }}</p>
        </div>
        <div class="flex flex-wrap items-center gap-2">
          <div class="inline-flex rounded-lg border border-slate-200 bg-slate-100 p-1">
            <button
              class="ui-button min-h-8 px-3"
              :class="activeWorkbench === 'objects' ? 'bg-white shadow-sm' : 'ui-button-ghost'"
              type="button"
              @click="activeWorkbench = 'objects'"
            >
              <Database />
              对象浏览
            </button>
            <button
              class="ui-button min-h-8 px-3"
              :class="activeWorkbench === 'sql' ? 'bg-white shadow-sm' : 'ui-button-ghost'"
              type="button"
              @click="openSqlWorkbench"
            >
              <Code />
              SQL 编辑器
            </button>
          </div>
          <button class="ui-button ui-button-secondary" type="button" @click="logout">
            <LogOut />
            断开连接
          </button>
        </div>
      </header>

      <div v-if="activeWorkbench === 'objects'" class="object-workbench">
        <div class="object-workbench-body">
        <div class="flex min-h-10 items-end gap-0 overflow-x-auto border-b border-slate-200 bg-white">
          <button
            class="flex min-h-10 items-center gap-2 border-r border-slate-200 px-4 text-sm font-semibold"
            :class="activeObjectTab === 'objects' ? 'border-t-2 border-t-teal-500 bg-white text-slate-950' : 'bg-slate-50 text-slate-500 hover:bg-white'"
            type="button"
            @click="activeObjectTab = 'objects'"
          >
            对象
          </button>
          <button
            v-for="tableName in openedTableNames"
            :key="tableName"
            class="flex min-h-10 items-center gap-2 border-r border-slate-200 px-4 text-sm font-semibold"
            :class="activeObjectTab === 'table' && schemaStore.currentTable === tableName ? 'border-t-2 border-t-teal-500 bg-white text-slate-950' : 'bg-slate-50 text-slate-500 hover:bg-white'"
            type="button"
            @click="activateTableTab(tableName)"
          >
            <Table2 :size="15" />
            <span class="max-w-[320px] truncate">{{ tableName }} @ {{ schemaStore.currentDatabase }} (local) - 表</span>
            <span class="grid h-5 w-5 place-items-center rounded hover:bg-slate-200" @click.stop="closeTableObjectTab(tableName)">
              <X :size="13" />
            </span>
          </button>
          <button
            v-for="editor in openedObjectEditors"
            :key="editor.id"
            class="flex min-h-10 items-center gap-2 border-r border-slate-200 px-4 text-sm font-semibold"
            :class="activeObjectTab === 'editor' && activeEditorId === editor.id ? 'border-t-2 border-t-teal-500 bg-white text-slate-950' : 'bg-slate-50 text-slate-500 hover:bg-white'"
            type="button"
            @click="activateObjectEditor(editor.id)"
          >
            <component :is="browserObjectIcons[editor.kind]" :size="15" />
            <span class="max-w-[320px] truncate">{{ editorTitle(editor) }}</span>
            <span class="grid h-5 w-5 place-items-center rounded hover:bg-slate-200" @click.stop="closeObjectEditor(editor.id)">
              <X :size="13" />
            </span>
          </button>
        </div>

        <div v-if="activeObjectTab === 'objects' && !schemaStore.currentDatabase" class="ui-empty">
          <div>
            <Database class="mx-auto mb-3 text-slate-400" :size="30" />
            <p class="font-semibold text-slate-700">请选择左侧数据库，或新建一个数据库</p>
            <p class="mt-1 text-sm text-slate-500">选中数据库后会加载表列表和后续操作入口。</p>
          </div>
        </div>

        <template v-if="schemaStore.currentDatabase">
          <section v-if="activeObjectTab === 'objects'" class="ui-card overflow-hidden">
            <div class="flex items-center justify-between gap-4 border-b border-slate-200 p-4 max-xl:flex-col max-xl:items-start">
              <div class="min-w-0">
                <h1 class="truncate text-lg font-semibold text-slate-950">{{ activeObjectLabel }}</h1>
                <p class="mt-1 text-sm text-slate-500">{{ activeObjectDescription }}</p>
              </div>
              <div v-if="activeObjectFolder === 'tables'" class="flex flex-wrap gap-2">
                <button class="ui-button ui-button-secondary" type="button" :disabled="!selectedTableObject || loading" @click="openSelectedTable">
                  <FolderOpen />
                  打开表
                </button>
                <button class="ui-button ui-button-secondary" type="button" :disabled="!selectedTableObject || loading" @click="modifySelectedTable">
                  <Pencil />
                  设计表
                </button>
                <button v-if="hasFeature('SCHEMA_CREATE')" class="ui-button ui-button-secondary" type="button" @click="openDatabaseDialog('edit')">
                  <Settings2 />
                  库配置
                </button>
                <button v-if="hasFeature('IMPORT_EXPORT')" class="ui-button ui-button-secondary" type="button" :disabled="loading" @click="downloadDatabaseSql">
                  <FileDown />
                  导出 SQL
                </button>
                <button v-if="hasFeature('SCHEMA_DROP')" class="ui-button ui-button-danger" type="button" @click="removeDatabase">
                  <Trash2 />
                  删除库
                </button>
                <button v-if="hasFeature('TABLE_CREATE')" class="ui-button ui-button-primary" type="button" @click="resetTableForm(); tableDialog = true">
                  <CirclePlus />
                  创建表
                </button>
                <button class="ui-button ui-button-danger" type="button" :disabled="!selectedTableObject" @click="removeSelectedTable">
                  <Trash2 />
                  删除表
                </button>
              </div>
              <div v-else-if="activeObjectFolder === 'views'" class="flex flex-wrap gap-2">
                <button class="ui-button ui-button-primary" type="button" @click="openObjectEditor('view', { mode: 'create' })">
                  <CirclePlus />
                  创建视图
                </button>
                <button class="ui-button ui-button-danger" type="button" :disabled="!selectedViewObject" @click="removeSelectedView">
                  <Trash2 />
                  删除视图
                </button>
              </div>
              <div v-else-if="activeObjectFolder === 'functions'" class="flex flex-wrap gap-2">
                <button class="ui-button ui-button-primary" type="button" @click="openObjectEditor('function', { mode: 'create' })">
                  <CirclePlus />
                  创建函数
                </button>
                <button class="ui-button ui-button-danger" type="button" :disabled="!selectedFunctionObject" @click="removeSelectedFunction">
                  <Trash2 />
                  删除函数
                </button>
              </div>
              <div v-else-if="activeObjectFolder === 'queries'" class="flex flex-wrap gap-2">
                <button class="ui-button ui-button-primary" type="button" @click="openObjectEditor('query', { mode: 'create' })">
                  <CirclePlus />
                  创建查询
                </button>
              </div>
            </div>

            <div v-if="activeObjectFolder !== 'tables' || tableDisplayMode === 'list'" class="p-4">
              <div class="ui-table-wrap max-h-[310px]">
                <table class="ui-table">
                  <thead>
                    <tr>
                      <th>名称</th>
                      <th>类型</th>
                      <th>说明</th>
                      <th>信息</th>
                      <th>更新时间</th>
                      <th v-if="activeObjectFolder === 'queries'">操作</th>
                    </tr>
                  </thead>
                  <tbody>
                    <tr
                      v-for="object in browserObjectRows"
                      :key="`${activeObjectFolder}-${object.kind}-${object.name}`"
                      :class="{ 'is-active': (object.name === selectedObjectName && object.kind === selectedObjectKind) || (object.kind === 'table' && object.name === schemaStore.currentTable) }"
                      @click="selectObject(object.name, object.kind)"
                      @dblclick="handleObjectDoubleClick(object)"
                    >
                      <td class="font-semibold text-teal-700">
                        <span class="inline-flex items-center gap-2">
                          <component :is="browserObjectIcons[object.kind]" :size="15" />
                          {{ object.name }}
                        </span>
                      </td>
                      <td>{{ object.type }}</td>
                      <td class="truncate-cell text-slate-600">{{ object.description }}</td>
                      <td>{{ object.meta }}</td>
                      <td class="text-slate-500">{{ object.time }}</td>
                      <td v-if="activeObjectFolder === 'queries' && object.kind === 'query'" class="text-center" @click.stop>
                        <button class="ui-button ui-button-link text-red-600" type="button" :disabled="loading" @click="removeSelectedQuery(object)">
                          <Trash2 :size="14" />
                          删除
                        </button>
                      </td>
                    </tr>
                    <tr v-if="!browserObjectRows.length">
                      <td :colspan="activeObjectFolder === 'queries' ? 6 : 5" class="text-center text-slate-500">暂无{{ activeObjectLabel }}</td>
                    </tr>
                  </tbody>
                </table>
              </div>
            </div>

            <ErDiagramView
              v-else-if="connection"
              :connection-id="connection.connectionId"
              :database-name="schemaStore.currentDatabase"
              :selected-table="selectedTableObject"
              @select-table="selectTableFromDiagram"
              @open-table="openTableFromDiagram"
            />
          </section>

          <section v-if="activeObjectTab === 'table' && schemaStore.currentTable && openedTableNames.includes(schemaStore.currentTable)" class="ui-card overflow-hidden">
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
                  <button
                    class="ui-button min-h-8 px-3"
                    :class="activeTab === 'indexes' ? 'bg-white shadow-sm' : 'ui-button-ghost'"
                    type="button"
                    @click="activeTab = 'indexes'"
                  >
                    <Settings2 />
                    索引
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

                <div v-else-if="activeTab === 'data'" class="grid gap-3">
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

                <div v-else-if="activeTab === 'indexes'" class="grid gap-3">
                  <div class="flex items-center justify-between">
                    <h3 class="font-semibold text-slate-950">索引列表</h3>
                    <button class="ui-button ui-button-secondary" type="button" @click="openIndexDialog()">
                      <CirclePlus />
                      创建索引
                    </button>
                  </div>
                  <div class="ui-table-wrap">
                    <table class="ui-table">
                      <thead>
                        <tr>
                          <th>索引名</th>
                          <th>类型</th>
                          <th>字段</th>
                          <th>顺序</th>
                          <th>操作</th>
                        </tr>
                      </thead>
                      <tbody>
                        <tr v-for="idx in currentIndexes" :key="idx.indexName + idx.ordinalPosition">
                          <td class="font-semibold text-slate-950">{{ idx.indexName }}</td>
                          <td>
                            <span class="ui-badge" :class="{
                              'ui-badge-primary': idx.indexType === 'PRIMARY',
                              'ui-badge-warning': idx.indexType === 'UNIQUE'
                            }">{{ idx.indexType }}</span>
                          </td>
                          <td>{{ idx.columnName }}</td>
                          <td>{{ idx.ordinalPosition }}</td>
                          <td>
                            <button
                              v-if="idx.ordinalPosition === 1"
                              class="ui-button ui-button-link"
                              type="button"
                              :disabled="idx.indexType === 'PRIMARY'"
                              @click="openIndexDialog(idx.indexName)"
                            >
                              编辑
                            </button>
                            <button
                              v-if="idx.ordinalPosition === 1"
                              class="ui-button ui-button-link text-red-600"
                              type="button"
                              :disabled="idx.indexType === 'PRIMARY'"
                              @click="removeIndex(idx.indexName)"
                            >
                              删除
                            </button>
                            <span v-else class="text-xs text-slate-400">同一索引</span>
                          </td>
                        </tr>
                        <tr v-if="!currentIndexes.length">
                          <td colspan="5" class="text-center text-slate-500">暂无索引</td>
                        </tr>
                      </tbody>
                    </table>
                  </div>
                </div>
              </div>
            </div>
          </section>

          <section v-if="activeObjectTab === 'editor' && activeObjectEditor" class="ui-card overflow-hidden">
            <div class="flex items-center justify-between gap-4 border-b border-slate-200 p-4 max-lg:flex-col max-lg:items-start">
              <div class="min-w-0">
                <div class="flex flex-wrap items-center gap-2">
                  <component :is="browserObjectIcons[activeObjectEditor.kind]" class="text-teal-700" :size="18" />
                  <h2 class="truncate text-lg font-semibold text-slate-950">{{ editorTitle(activeObjectEditor) }}</h2>
                  <span class="ui-badge">{{ activeObjectEditor.mode === 'create' ? '新建' : '已存在' }}</span>
                </div>
                <p class="mt-1 text-sm text-slate-500">
                  {{ sqlConnectionLabel }}
                </p>
              </div>
              <div class="flex flex-wrap gap-2">
                <button
                  class="ui-button ui-button-secondary"
                  type="button"
                  :disabled="loading"
                  @click="submitObjectEditor(activeObjectEditor)"
                >
                  <Save />
                  保存
                </button>
                <button
                  v-if="activeObjectEditor.kind === 'view'"
                  class="ui-button ui-button-primary"
                  type="button"
                  :disabled="activeObjectEditor.executing || !activeObjectEditor.querySql.trim()"
                  @click="executeEditorQuery(activeObjectEditor)"
                >
                  <Play />
                  执行查询
                </button>
                <button
                  v-else-if="activeObjectEditor.kind === 'function'"
                  class="ui-button ui-button-primary"
                  type="button"
                  :disabled="activeObjectEditor.executing || !activeObjectEditor.querySql.trim()"
                  @click="executeEditorQuery(activeObjectEditor)"
                >
                  <Play />
                  执行查询
                </button>
                <button
                  v-else
                  class="ui-button ui-button-primary"
                  type="button"
                  :disabled="activeObjectEditor.executing || !activeObjectEditor.querySql.trim()"
                  @click="executeEditorQuery(activeObjectEditor)"
                >
                  <Play />
                  执行查询
                </button>
              </div>
            </div>

            <div class="grid gap-4 p-4">
              <div v-if="activeObjectEditor.kind !== 'query'" class="grid gap-2">
                <div class="flex items-center justify-between gap-3">
                  <h3 class="font-semibold text-slate-950">{{ activeObjectEditor.kind === 'view' ? '视图定义 SQL' : '函数定义 SQL' }}</h3>
                  <span class="text-xs text-slate-500">{{ activeObjectEditor.kind === 'view' ? 'CREATE OR REPLACE VIEW' : 'MySQL FUNCTION' }}</span>
                </div>
                <div class="h-[280px] min-h-[220px]">
                  <SqlEditor
                    v-model="activeObjectEditor.definitionSql"
                    :connection-id="connection?.connectionId || ''"
                  />
                </div>
              </div>

              <div class="grid gap-2">
                <div class="flex items-center justify-between gap-3">
                  <h3 class="font-semibold text-slate-950">{{ activeObjectEditor.kind === 'function' ? '测试查询 SQL' : '查询 SQL' }}</h3>
                  <span class="text-xs text-slate-500">SELECT</span>
                </div>
                <div class="h-[240px] min-h-[200px]">
                  <SqlEditor
                    ref="activeEditorQueryRef"
                    v-model="activeObjectEditor.querySql"
                    :connection-id="connection?.connectionId || ''"
                    @execute="runActiveEditorQuery"
                  />
                </div>
              </div>

              <SqlResultPanel :result="activeObjectEditor.result" :loading="activeObjectEditor.executing" />
            </div>
          </section>

          <!-- 视图管理 -->
          <section v-if="activeSubTab === 'views'" class="ui-card overflow-hidden">
            <div class="flex items-center justify-between gap-4 border-b border-slate-200 p-4">
              <div class="min-w-0">
                <h2 class="truncate text-lg font-semibold text-slate-950">视图管理</h2>
                <p class="mt-1 text-sm text-slate-500">创建、查看和删除数据库视图</p>
              </div>
              <button class="ui-button ui-button-primary" type="button" @click="openObjectEditor('view', { mode: 'create' })">
                <CirclePlus />
                创建视图
              </button>
            </div>
            <div v-if="!currentView" class="p-4">
              <div class="ui-table-wrap max-h-[400px]">
                <table class="ui-table">
                  <thead>
                    <tr>
                      <th>视图名</th>
                      <th>定义</th>
                      <th>备注</th>
                      <th>字符集</th>
                      <th>操作</th>
                    </tr>
                  </thead>
                  <tbody>
                    <tr v-for="view in schemaStore.views" :key="view.name">
                      <td class="font-semibold text-teal-700">{{ view.name }}</td>
                      <td class="truncate-cell max-w-[300px]">{{ view.definition }}</td>
                      <td class="truncate-cell">{{ view.comment || '-' }}</td>
                      <td>{{ view.characterSetName }}</td>
                      <td>
                        <button class="ui-button ui-button-link" type="button" @click="currentView = view.name">
                          查看
                        </button>
                        <button class="ui-button ui-button-link" type="button" @click="openObjectEditor('view', { mode: 'edit', name: view.name })">
                          编辑
                        </button>
                        <button class="ui-button ui-button-link text-red-600" type="button" @click="removeView(view.name)">
                          删除
                        </button>
                      </td>
                    </tr>
                    <tr v-if="!schemaStore.views.length">
                      <td colspan="5" class="text-center text-slate-500">暂无视图</td>
                    </tr>
                  </tbody>
                </table>
              </div>
            </div>
            <div v-else class="p-4">
              <div class="flex items-center justify-between mb-4">
                <h3 class="font-semibold text-slate-950">{{ currentView }}</h3>
                <button class="ui-button ui-button-secondary" type="button" @click="currentView = ''">
                  返回列表
                </button>
              </div>
              <div class="ui-table-wrap">
                <table class="ui-table">
                  <thead>
                    <tr>
                      <th>属性</th>
                      <th>值</th>
                    </tr>
                  </thead>
                  <tbody>
                    <tr v-for="view in schemaStore.views.filter(v => v.name === currentView)" :key="view.name">
                      <td class="font-semibold text-slate-950">定义</td>
                      <td><code class="rounded bg-slate-100 px-2 py-1 text-xs whitespace-pre-wrap">{{ view.definition }}</code></td>
                    </tr>
                    <tr v-for="view in schemaStore.views.filter(v => v.name === currentView)" :key="view.name + '-comment'">
                      <td class="font-semibold text-slate-950">备注</td>
                      <td>{{ view.comment || '-' }}</td>
                    </tr>
                  </tbody>
                </table>
              </div>
            </div>
          </section>
        </template>
        </div>

        <div v-if="activeObjectTab === 'objects' && activeObjectFolder === 'tables' && schemaStore.currentDatabase" class="object-view-statusbar">
          <div class="object-view-count">{{ schemaStore.tables.length }} 表</div>
          <div class="object-view-context">
            <span>
              <Database :size="15" />
              local
            </span>
            <span>
              <Database :size="15" />
              {{ schemaStore.currentDatabase }}
            </span>
          </div>
          <div class="object-view-switch" aria-label="表展示方式">
            <button
              type="button"
              title="列表视图"
              aria-label="列表视图"
              :class="{ 'is-active': tableDisplayMode === 'list' }"
              @click="tableDisplayMode = 'list'"
            >
              <Rows3 :size="16" />
            </button>
            <button
              type="button"
              title="ER 图视图"
              aria-label="ER 图视图"
              :class="{ 'is-active': tableDisplayMode === 'er' }"
              @click="tableDisplayMode = 'er'"
            >
              <Network :size="16" />
            </button>
          </div>
        </div>
      </div>

      <div v-else class="flex min-h-0 flex-1 flex-col">
        <div class="flex min-h-12 items-center justify-between gap-3 border-b border-slate-200 bg-white px-4 max-md:flex-col max-md:items-start max-md:py-3">
          <div class="min-w-0">
            <div class="flex flex-wrap items-center gap-2">
              <h1 class="text-base font-semibold text-slate-950">SQL 编辑器</h1>
              <span class="ui-badge">{{ sqlConnectionLabel }}</span>
            </div>
            <p class="mt-1 text-xs text-slate-500">编辑区在右侧工作区内，左侧对象树保持可见，便于参照库表。</p>
          </div>
          <div class="flex flex-wrap gap-2">
            <button class="ui-button ui-button-secondary" type="button" @click="showSqlHistory = !showSqlHistory">
              <PanelRightOpen v-if="!showSqlHistory" />
              <PanelRightClose v-else />
              历史
            </button>
            <button
              class="ui-button ui-button-primary"
              type="button"
              :disabled="sqlExecuting || !connection || !sqlInput.trim()"
              @click="executeWorkbenchSql()"
            >
              <Play />
              {{ sqlExecuting ? '执行中...' : '执行 SQL' }}
            </button>
          </div>
        </div>

        <div class="grid min-h-0 flex-1 grid-cols-[minmax(0,1fr)_300px] max-xl:grid-cols-1">
          <section class="flex min-h-0 min-w-0 flex-col">
            <div class="min-h-[320px] flex-1 p-3">
              <SqlEditor
                ref="sqlWorkbenchEditorRef"
                v-model="sqlInput"
                :connection-id="connection?.connectionId || ''"
                @execute="executeWorkbenchSql"
              />
            </div>
            <SqlResultPanel :result="sqlResult" :loading="sqlExecuting" />
          </section>

          <aside v-if="showSqlHistory" class="min-h-0 border-l border-slate-200 bg-white max-xl:h-[280px] max-xl:border-l-0 max-xl:border-t">
            <SqlHistoryPanel
              :connection-id="connection?.connectionId || ''"
              @load-sql="loadSqlFromHistory"
              @close="showSqlHistory = false"
            />
          </aside>
        </div>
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
      <section class="app-dialog app-dialog-lg schema-dialog">
        <div class="schema-dialog-header">
          <div class="flex min-w-0 items-start gap-3">
            <div class="schema-dialog-icon">
              <Table2 />
            </div>
            <div class="min-w-0">
              <h2 class="text-lg font-semibold text-slate-950">创建数据表</h2>
              <p class="mt-1 text-sm text-slate-500">定义表名、字段类型和常用约束</p>
              <div class="mt-3 flex flex-wrap gap-2">
                <span class="ui-badge ui-badge-primary">
                  <Database :size="14" />
                  {{ schemaStore.currentDatabase || '未选择库' }}
                </span>
                <span class="ui-badge">
                  <Columns3 :size="14" />
                  {{ tableForm.columns.length }} 个字段
                </span>
                <span class="ui-badge">
                  {{ tableForm.columns.filter((column) => column.primaryKey).length }} 个主键
                </span>
              </div>
            </div>
          </div>
          <button class="ui-button ui-button-ghost" type="button" aria-label="关闭" @click="tableDialog = false">
            <X />
          </button>
        </div>

        <div class="schema-dialog-body">
          <div class="schema-section">
            <div class="schema-section-title">
              <div>
                <h3>基础信息</h3>
                <p>建议使用小写字母、数字和下划线命名</p>
              </div>
            </div>
            <div class="schema-basic-grid">
              <div>
                <label class="ui-label" for="table-name">表名</label>
                <input id="table-name" v-model.trim="tableForm.tableName" class="ui-input schema-input-strong" placeholder="例如 user_profile" />
              </div>
              <div>
                <label class="ui-label" for="table-comment">表备注</label>
                <input id="table-comment" v-model.trim="tableForm.comment" class="ui-input" placeholder="用于对象浏览说明" />
              </div>
            </div>
          </div>

          <div class="schema-section schema-section-flush">
            <div class="schema-section-title">
              <div>
                <h3>字段设计</h3>
                <p>常用字段属性保持同一行编辑，复杂约束可后续在 SQL 编辑器中补充</p>
              </div>
              <button class="ui-button ui-button-secondary" type="button" @click="addColumn">
                <CirclePlus />
                添加字段
              </button>
            </div>

            <div class="schema-table-wrap">
              <table class="schema-table">
                <thead>
                  <tr>
                    <th class="w-row">#</th>
                    <th class="w-name">字段名</th>
                    <th class="w-type">类型</th>
                    <th class="w-num">长度</th>
                    <th class="w-num">精度</th>
                    <th class="w-num">小数</th>
                    <th class="w-check">主键</th>
                    <th class="w-check">自增</th>
                    <th class="w-check">可空</th>
                    <th class="w-value">默认值</th>
                    <th class="w-note">备注</th>
                    <th class="w-action">操作</th>
                  </tr>
                </thead>
                <tbody>
                  <tr v-for="(column, index) in tableForm.columns" :key="index">
                    <td class="schema-row-index">{{ index + 1 }}</td>
                    <td>
                      <input v-model.trim="column.name" class="ui-input schema-field-input" placeholder="column_name" required />
                    </td>
                    <td>
                      <select v-model="column.dataType" class="ui-select schema-field-input">
                        <option v-for="type in typeOptions" :key="type" :value="type">{{ type }}</option>
                      </select>
                    </td>
                    <td><input v-model.number="column.length" class="ui-input schema-field-input" type="number" min="1" placeholder="-" /></td>
                    <td><input v-model.number="column.precision" class="ui-input schema-field-input" type="number" min="1" placeholder="-" /></td>
                    <td><input v-model.number="column.scale" class="ui-input schema-field-input" type="number" min="0" placeholder="-" /></td>
                    <td>
                      <label class="schema-check" :class="{ 'is-checked': column.primaryKey }">
                        <input v-model="column.primaryKey" type="checkbox" />
                        <span>PK</span>
                      </label>
                    </td>
                    <td>
                      <label class="schema-check" :class="{ 'is-checked': column.autoIncrement }">
                        <input v-model="column.autoIncrement" type="checkbox" />
                        <span>AI</span>
                      </label>
                    </td>
                    <td>
                      <label class="schema-check" :class="{ 'is-checked': column.nullable }">
                        <input v-model="column.nullable" type="checkbox" />
                        <span>NULL</span>
                      </label>
                    </td>
                    <td><input v-model.trim="column.defaultValue" class="ui-input schema-field-input" placeholder="NULL" /></td>
                    <td><input v-model.trim="column.comment" class="ui-input schema-field-input" placeholder="字段说明" /></td>
                    <td>
                      <button class="schema-icon-action" type="button" title="删除字段" aria-label="删除字段" :disabled="tableForm.columns.length <= 1" @click="removeColumn(index)">
                        <Trash2 />
                      </button>
                    </td>
                  </tr>
                </tbody>
              </table>
            </div>
          </div>
        </div>

        <div class="schema-dialog-footer">
          <div class="text-sm text-slate-500">
            创建后会刷新当前库的表列表。
          </div>
          <div class="flex justify-end gap-2">
            <button class="ui-button ui-button-secondary" type="button" @click="tableDialog = false">取消</button>
            <button class="ui-button ui-button-primary" type="button" :disabled="loading || !tableForm.tableName.trim()" @click="submitTable">
              <Braces />
              创建
            </button>
          </div>
        </div>
      </section>
    </div>

    <div v-if="modifyDialog" class="app-dialog-backdrop" role="dialog" aria-modal="true">
      <section class="app-dialog app-dialog-lg schema-dialog">
        <div class="schema-dialog-header">
          <div class="flex min-w-0 items-start gap-3">
            <div class="schema-dialog-icon">
              <Table2 />
            </div>
            <div class="min-w-0">
              <h2 class="text-lg font-semibold text-slate-950">修改表结构</h2>
              <p class="mt-1 text-sm text-slate-500">编辑字段、表名和备注，保存前会自动对比变更</p>
              <div class="mt-3 flex flex-wrap gap-2">
                <span class="ui-badge ui-badge-primary">
                  <Database :size="14" />
                  {{ schemaStore.currentDatabase || '未选择库' }}
                </span>
                <span class="ui-badge">
                  <Columns3 :size="14" />
                  {{ modifyForm.columns.length }} 个字段
                </span>
                <span class="ui-badge">
                  原表：{{ schemaStore.currentTable || '-' }}
                </span>
              </div>
            </div>
          </div>
          <button class="ui-button ui-button-ghost" type="button" aria-label="关闭" @click="modifyDialog = false">
            <X />
          </button>
        </div>

        <div class="schema-dialog-body">
          <div class="schema-section">
            <div class="schema-section-title">
              <div>
                <h3>基础信息</h3>
                <p>修改表名会生成重命名操作，备注变更会单独保存</p>
              </div>
            </div>
            <div class="schema-basic-grid">
              <div>
                <label class="ui-label" for="modify-table-name">表名</label>
                <input id="modify-table-name" v-model.trim="modifyForm.tableName" class="ui-input schema-input-strong" />
              </div>
              <div>
                <label class="ui-label" for="modify-table-comment">表备注</label>
                <input id="modify-table-comment" v-model.trim="modifyForm.comment" class="ui-input" placeholder="用于对象浏览说明" />
              </div>
            </div>
          </div>

          <div class="schema-section schema-section-flush">
            <div class="schema-section-title">
              <div>
                <h3>字段设计</h3>
                <p>删除、类型和约束变更会在确认后直接写入数据库</p>
              </div>
              <button class="ui-button ui-button-secondary" type="button" @click="addModifyColumn">
                <CirclePlus />
                添加字段
              </button>
            </div>

            <div class="schema-table-wrap">
              <table class="schema-table">
                <thead>
                  <tr>
                    <th class="w-row">#</th>
                    <th class="w-name">字段名</th>
                    <th class="w-type">类型</th>
                    <th class="w-num">长度</th>
                    <th class="w-num">精度</th>
                    <th class="w-num">小数</th>
                    <th class="w-check">主键</th>
                    <th class="w-check">自增</th>
                    <th class="w-check">可空</th>
                    <th class="w-value">默认值</th>
                    <th class="w-note">备注</th>
                    <th class="w-action">操作</th>
                  </tr>
                </thead>
                <tbody>
                  <tr v-for="(column, index) in modifyForm.columns" :key="index">
                    <td class="schema-row-index">{{ index + 1 }}</td>
                    <td>
                      <input v-model.trim="column.name" class="ui-input schema-field-input" placeholder="column_name" required />
                    </td>
                    <td>
                      <select v-model="column.dataType" class="ui-select schema-field-input">
                        <option v-for="type in typeOptions" :key="type" :value="type">{{ type }}</option>
                      </select>
                    </td>
                    <td><input v-model.number="column.length" class="ui-input schema-field-input" type="number" min="1" placeholder="-" /></td>
                    <td><input v-model.number="column.precision" class="ui-input schema-field-input" type="number" min="1" placeholder="-" /></td>
                    <td><input v-model.number="column.scale" class="ui-input schema-field-input" type="number" min="0" placeholder="-" /></td>
                    <td>
                      <label class="schema-check" :class="{ 'is-checked': column.primaryKey }">
                        <input v-model="column.primaryKey" type="checkbox" />
                        <span>PK</span>
                      </label>
                    </td>
                    <td>
                      <label class="schema-check" :class="{ 'is-checked': column.autoIncrement }">
                        <input v-model="column.autoIncrement" type="checkbox" />
                        <span>AI</span>
                      </label>
                    </td>
                    <td>
                      <label class="schema-check" :class="{ 'is-checked': column.nullable }">
                        <input v-model="column.nullable" type="checkbox" />
                        <span>NULL</span>
                      </label>
                    </td>
                    <td><input v-model.trim="column.defaultValue" class="ui-input schema-field-input" placeholder="NULL" /></td>
                    <td><input v-model.trim="column.comment" class="ui-input schema-field-input" placeholder="字段说明" /></td>
                    <td>
                      <button class="schema-icon-action" type="button" title="删除字段" aria-label="删除字段" :disabled="modifyForm.columns.length <= 1" @click="removeModifyColumn(index)">
                        <Trash2 />
                      </button>
                    </td>
                  </tr>
                </tbody>
              </table>
            </div>
          </div>
        </div>

        <div class="schema-dialog-footer">
          <div class="text-sm text-slate-500">
            保存前会弹出确认，避免误改线上结构。
          </div>
          <div class="flex justify-end gap-2">
            <button class="ui-button ui-button-secondary" type="button" @click="modifyDialog = false">取消</button>
            <button class="ui-button ui-button-primary" type="button" :disabled="loading || !modifyForm.tableName.trim()" @click="submitModify">
              <Save />
              保存
            </button>
          </div>
        </div>
      </section>
    </div>

    <!-- 创建视图弹窗 -->
    <div v-if="viewDialog" class="app-dialog-backdrop" role="dialog" aria-modal="true">
      <section class="app-dialog">
        <div class="flex items-center justify-between border-b border-slate-200 p-5">
          <div>
            <h2 class="text-lg font-semibold text-slate-950">创建视图</h2>
            <p class="mt-1 text-sm text-slate-500">基于 SELECT 语句创建视图</p>
          </div>
          <button class="ui-button ui-button-ghost" type="button" aria-label="关闭" @click="viewDialog = false">
            <X />
          </button>
        </div>
        <div class="grid gap-4 p-5">
          <div>
            <label class="ui-label" for="view-name">视图名</label>
            <input id="view-name" v-model.trim="viewForm.viewName" class="ui-input" />
          </div>
          <div>
            <label class="ui-label" for="view-definition">视图定义（SELECT 语句）</label>
            <textarea id="view-definition" v-model.trim="viewForm.viewDefinition" class="ui-input ui-input-textarea" rows="6" placeholder="SELECT * FROM table WHERE ..."></textarea>
          </div>
          <div>
            <label class="ui-label" for="view-comment">备注</label>
            <input id="view-comment" v-model.trim="viewForm.comment" class="ui-input" />
          </div>
        </div>
        <div class="flex justify-end gap-2 border-t border-slate-200 p-4">
          <button class="ui-button ui-button-secondary" type="button" @click="viewDialog = false">取消</button>
          <button class="ui-button ui-button-primary" type="button" :disabled="loading" @click="submitView">
            <Save />
            创建
          </button>
        </div>
      </section>
    </div>

    <!-- 创建索引弹窗 -->
    <div v-if="indexDialog" class="app-dialog-backdrop" role="dialog" aria-modal="true">
      <section class="app-dialog">
        <div class="flex items-center justify-between border-b border-slate-200 p-5">
          <div>
            <h2 class="text-lg font-semibold text-slate-950">{{ indexDialogMode === 'edit' ? '编辑索引' : '创建索引' }}</h2>
            <p class="mt-1 text-sm text-slate-500">{{ indexDialogMode === 'edit' ? '调整索引类型和字段后保存' : '为当前表创建索引' }}</p>
          </div>
          <button class="ui-button ui-button-ghost" type="button" aria-label="关闭" @click="indexDialog = false">
            <X />
          </button>
        </div>
        <div class="grid gap-4 p-5">
          <div>
            <label class="ui-label" for="index-name">索引名</label>
            <input id="index-name" v-model.trim="indexForm.indexName" class="ui-input" />
          </div>
          <div>
            <label class="ui-label" for="index-type">索引类型</label>
            <select id="index-type" v-model="indexForm.indexType" class="ui-select">
              <option value="INDEX">普通索引</option>
              <option value="UNIQUE">唯一索引</option>
              <option value="FULLTEXT">全文索引</option>
            </select>
          </div>
          <div>
            <label class="ui-label">索引字段</label>
            <div class="flex flex-wrap gap-2">
              <button v-for="col in (schemaStore.tableDetail?.columns || [])" :key="col.name"
                class="ui-button"
                :class="indexForm.columnNames.includes(col.name) ? 'ui-button-primary' : 'ui-button-secondary'"
                type="button"
                @click="toggleIndexColumn(col.name)">
                {{ col.name }}
              </button>
            </div>
          </div>
        </div>
        <div class="flex justify-end gap-2 border-t border-slate-200 p-4">
          <button class="ui-button ui-button-secondary" type="button" @click="indexDialog = false">取消</button>
          <button class="ui-button ui-button-primary" type="button" :disabled="loading || !indexForm.columnNames.length" @click="submitIndex">
            <Save />
            {{ indexDialogMode === 'edit' ? '保存' : '创建' }}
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

    <div v-if="namePromptDialog.open" class="app-dialog-backdrop" role="dialog" aria-modal="true">
      <section class="app-dialog max-w-[420px]">
        <form @submit.prevent="resolveNamePrompt(true)">
          <div class="border-b border-slate-200 p-5">
            <h2 class="text-lg font-semibold text-slate-950">{{ namePromptDialog.title }}</h2>
            <p class="mt-1 text-sm text-slate-500">请输入名称后继续保存。</p>
          </div>
          <div class="p-5">
            <label class="ui-label" for="object-name-prompt">{{ namePromptDialog.label }}</label>
            <input
              id="object-name-prompt"
              v-model.trim="namePromptDialog.value"
              class="ui-input"
              :placeholder="namePromptDialog.placeholder"
              autofocus
            />
          </div>
          <div class="flex justify-end gap-2 border-t border-slate-200 p-4">
            <button class="ui-button ui-button-secondary" type="button" @click="resolveNamePrompt(false)">取消</button>
            <button class="ui-button ui-button-primary" type="submit" :disabled="!namePromptDialog.value.trim()">
              <Save />
              保存
            </button>
          </div>
        </form>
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
      :key="toastKey"
      class="app-toast"
      :class="{
        'is-success': toast.kind === 'success',
        'is-error': toast.kind === 'error',
        'is-info': toast.kind === 'info'
      }"
      role="status"
      aria-live="polite"
    >
      <div class="app-toast-inner">
        <div class="app-toast-icon">
          <CheckCircle2 v-if="toast.kind === 'success'" />
          <XCircle v-else-if="toast.kind === 'error'" />
          <Info v-else />
        </div>
        <div class="app-toast-body">
          <p class="app-toast-title">{{ toast.title }}</p>
          <p v-if="toast.message" class="app-toast-message">{{ toast.message }}</p>
        </div>
        <button class="app-toast-close" type="button" @click="toast.show = false" aria-label="关闭通知">
          <X />
        </button>
      </div>
    </div>
  </main>
</template>
