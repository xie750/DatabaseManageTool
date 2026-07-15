import { request, unwrap } from './request';
import type { CreateTableRequest, TableDetailVO, TableVO, UpdateTableRequest } from '../types/table';

export function listTables(connectionId: string, databaseName: string) {
  return unwrap<TableVO[]>(request.get(`/connections/${connectionId}/databases/${databaseName}/tables`));
}

export function getTable(connectionId: string, databaseName: string, tableName: string) {
  return unwrap<TableDetailVO>(request.get(`/connections/${connectionId}/databases/${databaseName}/tables/${tableName}`));
}

export function createTable(connectionId: string, databaseName: string, data: CreateTableRequest) {
  return unwrap<void>(request.post(`/connections/${connectionId}/databases/${databaseName}/tables`, data));
}

export function updateTable(connectionId: string, databaseName: string, tableName: string, data: UpdateTableRequest) {
  return unwrap<void>(request.put(`/connections/${connectionId}/databases/${databaseName}/tables/${tableName}`, data));
}

export function dropTable(connectionId: string, databaseName: string, tableName: string) {
  return unwrap<void>(request.delete(`/connections/${connectionId}/databases/${databaseName}/tables/${tableName}`, { params: { confirm: true } }));
}
