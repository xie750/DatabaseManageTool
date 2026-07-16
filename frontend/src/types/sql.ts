export interface SqlExecuteRequest {
  sql: string;
  databaseName?: string;
  page?: number;
  pageSize?: number;
}

export interface SqlResultColumn {
  name: string;
  type: string;
  nullable: boolean;
}

export interface SqlResultRow {
  values: Record<string, unknown>;
}

export interface SqlExecuteResponse {
  success: boolean;
  error: string;
  affectedRows: number;
  elapsedMs: number;
  columns: SqlResultColumn[];
  rows: SqlResultRow[];
  totalRows: number;
  page: number;
  pageSize: number;
}

export interface SqlHistoryVO {
  id: number;
  connectionId: string;
  sql: string;
  executedAt: string;
  affectedRows: number;
  elapsedMs: number;
  success: boolean;
  error: string;
}

export interface SavedQueryVO {
  id: number;
  databaseName: string;
  name: string;
  sqlText: string;
  createdAt: string;
  updatedAt: string;
}

export interface SaveQueryRequest {
  name: string;
  sqlText: string;
}
