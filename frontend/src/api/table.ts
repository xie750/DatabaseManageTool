import { pathSegment, request, unwrap } from './request';
import type { CreateTableRequest, TableDetailVO, TableVO, UpdateTableRequest } from '../types/table';

function tablesPath(connectionId: string, databaseName: string) {
  return `/connections/${pathSegment(connectionId)}/databases/${pathSegment(databaseName)}/tables`;
}

function tablePath(connectionId: string, databaseName: string, tableName: string) {
  return `${tablesPath(connectionId, databaseName)}/${pathSegment(tableName)}`;
}

export function listTables(connectionId: string, databaseName: string) {
  return unwrap<TableVO[]>(request.get(tablesPath(connectionId, databaseName)));
}

export function getTable(connectionId: string, databaseName: string, tableName: string) {
  return unwrap<TableDetailVO>(request.get(tablePath(connectionId, databaseName, tableName)));
}

export function createTable(connectionId: string, databaseName: string, data: CreateTableRequest) {
  return unwrap<void>(request.post(tablesPath(connectionId, databaseName), data));
}

export function updateTable(connectionId: string, databaseName: string, tableName: string, data: UpdateTableRequest) {
  return unwrap<void>(request.put(tablePath(connectionId, databaseName, tableName), data));
}

export function dropTable(connectionId: string, databaseName: string, tableName: string) {
  return unwrap<void>(request.delete(tablePath(connectionId, databaseName, tableName), { params: { confirm: true } }));
}
