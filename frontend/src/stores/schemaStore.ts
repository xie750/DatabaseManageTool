import { reactive } from 'vue';
import type { DatabaseVO } from '../types/database';
import type { TableDetailVO, TableVO } from '../types/table';
import type { PageResult } from '../types/common';
import type { RowData } from '../types/data';

export const schemaStore = reactive<{
  databases: DatabaseVO[];
  tables: TableVO[];
  currentDatabase: string;
  currentTable: string;
  tableDetail: TableDetailVO | null;
  rows: PageResult<RowData>;
}>({
  databases: [],
  tables: [],
  currentDatabase: '',
  currentTable: '',
  tableDetail: null,
  rows: { page: 1, pageSize: 20, total: 0, records: [] }
});

export function selectDatabase(databaseName: string) {
  schemaStore.currentDatabase = databaseName;
  schemaStore.currentTable = '';
  schemaStore.tableDetail = null;
  schemaStore.rows = { page: 1, pageSize: 20, total: 0, records: [] };
}

export function selectTable(tableName: string) {
  schemaStore.currentTable = tableName;
  schemaStore.rows = { page: 1, pageSize: 20, total: 0, records: [] };
}
