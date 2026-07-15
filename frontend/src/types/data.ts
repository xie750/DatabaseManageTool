export type RowData = Record<string, unknown>;

export interface RowCreateRequest {
  row: RowData;
}

export interface RowUpdateRequest {
  primaryKey: string;
  primaryValue: unknown;
  row: RowData;
  confirm: boolean;
}

export interface RowDeleteRequest {
  primaryKey: string;
  primaryValue: unknown;
  confirm: boolean;
}
