import { request, unwrap } from './request';
import type { PageResult } from '../types/common';
import type { RowCreateRequest, RowData, RowDeleteRequest, RowUpdateRequest } from '../types/data';

export function pageRows(connectionId: string, databaseName: string, tableName: string, page: number, pageSize: number) {
  return unwrap<PageResult<RowData>>(request.get(`/connections/${connectionId}/databases/${databaseName}/tables/${tableName}/rows`, {
    params: { page, pageSize }
  }));
}

export function insertRow(connectionId: string, databaseName: string, tableName: string, data: RowCreateRequest) {
  return unwrap<void>(request.post(`/connections/${connectionId}/databases/${databaseName}/tables/${tableName}/rows`, data));
}

export function updateRow(connectionId: string, databaseName: string, tableName: string, data: RowUpdateRequest) {
  return unwrap<void>(request.put(`/connections/${connectionId}/databases/${databaseName}/tables/${tableName}/rows`, data));
}

export function deleteRow(connectionId: string, databaseName: string, tableName: string, data: RowDeleteRequest) {
  return unwrap<void>(request.delete(`/connections/${connectionId}/databases/${databaseName}/tables/${tableName}/rows`, { data }));
}
