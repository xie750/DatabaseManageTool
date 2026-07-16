export interface ColumnDefinition {
  name: string;
  dataType: string;
  length?: number | null;
  precision?: number | null;
  scale?: number | null;
  primaryKey: boolean;
  autoIncrement: boolean;
  nullable: boolean;
  defaultValue?: string | null;
  comment?: string | null;
}

export interface CreateTableRequest {
  tableName: string;
  comment?: string | null;
  columns: ColumnDefinition[];
}

export enum TableOperationType {
  ADD_COLUMN = 'ADD_COLUMN',
  DROP_COLUMN = 'DROP_COLUMN',
  MODIFY_COLUMN = 'MODIFY_COLUMN',
  RENAME_TABLE = 'RENAME_TABLE',
  SET_COMMENT = 'SET_COMMENT'
}

export interface TableOperation {
  type: TableOperationType;
  column: ColumnDefinition;
}

export interface UpdateTableRequest {
  operations: TableOperation[];
  confirm: boolean;
}

export interface TableVO {
  name: string;
  comment: string;
  rowsCount: number;
  createTime: string;
  updateTime: string;
}

export interface ColumnVO {
  name: string;
  dataType: string;
  columnType: string;
  primaryKey: boolean;
  autoIncrement: boolean;
  nullable: boolean;
  defaultValue: string | null;
  comment: string;
}

export interface TableDetailVO {
  tableName: string;
  comment: string;
  columns: ColumnVO[];
}
