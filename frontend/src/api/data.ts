import { pathSegment, request, unwrap } from './request';
import type { PageResult } from '../types/common';
import type { RowCreateRequest, RowData, RowDeleteRequest, RowUpdateRequest } from '../types/data';

function rowsPath(connectionId: string, databaseName: string, tableName: string) {
  return `/connections/${pathSegment(connectionId)}/databases/${pathSegment(databaseName)}/tables/${pathSegment(tableName)}/rows`;
}

export function pageRows(connectionId: string, databaseName: string, tableName: string, page: number, pageSize: number) {
  return unwrap<PageResult<RowData>>(request.get(rowsPath(connectionId, databaseName, tableName), {
    params: { page, pageSize }
  }));
}

export function insertRow(connectionId: string, databaseName: string, tableName: string, data: RowCreateRequest) {
  return unwrap<void>(request.post(rowsPath(connectionId, databaseName, tableName), data));
}

export function updateRow(connectionId: string, databaseName: string, tableName: string, data: RowUpdateRequest) {
  return unwrap<void>(request.put(rowsPath(connectionId, databaseName, tableName), data));
}

export function deleteRow(connectionId: string, databaseName: string, tableName: string, data: RowDeleteRequest) {
  return unwrap<void>(request.delete(rowsPath(connectionId, databaseName, tableName), { data }));
}
