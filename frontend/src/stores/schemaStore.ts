import { reactive } from 'vue';
import type { DatabaseVO } from '../types/database';
import type { TableDetailVO, TableVO } from '../types/table';
import type { PageResult } from '../types/common';
import type { RowData } from '../types/data';
import type { ViewVO } from '../types/view';
import type { SavedQueryVO } from '../types/sql';

export const schemaStore = reactive<{
  databases: DatabaseVO[];
  tables: TableVO[];
  currentDatabase: string;
  currentTable: string;
  tableDetail: TableDetailVO | null;
  rows: PageResult<RowData>;
  views: ViewVO[];
  procedures: Record<string, unknown>[];
  functions: Record<string, unknown>[];
  triggers: Record<string, unknown>[];
  events: Record<string, unknown>[];
  savedQueries: SavedQueryVO[];
}>({
  databases: [],
  tables: [],
  currentDatabase: '',
  currentTable: '',
  tableDetail: null,
  rows: { page: 1, pageSize: 20, total: 0, records: [] },
  views: [],
  procedures: [],
  functions: [],
  triggers: [],
  events: [],
  savedQueries: []
});

export const folderState = reactive<Record<string, {
  tables: boolean;
  views: boolean;
  functions: boolean;
  queries: boolean;
}>>({});

export function selectDatabase(databaseName: string) {
  schemaStore.currentDatabase = databaseName;
  schemaStore.currentTable = '';
  schemaStore.tableDetail = null;
  schemaStore.rows = { page: 1, pageSize: 20, total: 0, records: [] };
  schemaStore.views = [];
  schemaStore.procedures = [];
  schemaStore.functions = [];
  schemaStore.triggers = [];
  schemaStore.events = [];
  schemaStore.savedQueries = [];
}

export function selectTable(tableName: string) {
  schemaStore.currentTable = tableName;
  schemaStore.rows = { page: 1, pageSize: 20, total: 0, records: [] };
}

export function resetSchemaState() {
  schemaStore.databases = [];
  schemaStore.tables = [];
  schemaStore.currentDatabase = '';
  schemaStore.currentTable = '';
  schemaStore.tableDetail = null;
  schemaStore.rows = { page: 1, pageSize: 20, total: 0, records: [] };
  schemaStore.views = [];
  schemaStore.procedures = [];
  schemaStore.functions = [];
  schemaStore.triggers = [];
  schemaStore.events = [];
  schemaStore.savedQueries = [];
  Object.keys(folderState).forEach((key) => delete folderState[key]);
}
