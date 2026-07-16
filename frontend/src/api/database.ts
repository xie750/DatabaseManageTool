import { request, unwrap } from './request';
import type { CreateDatabaseRequest, DatabaseVO, UpdateDatabaseRequest } from '../types/database';

export function listDatabases(connectionId: string) {
  return unwrap<DatabaseVO[]>(request.get(`/connections/${connectionId}/databases`));
}

export function createDatabase(connectionId: string, data: CreateDatabaseRequest) {
  return unwrap<void>(request.post(`/connections/${connectionId}/databases`, data));
}

export function updateDatabase(connectionId: string, databaseName: string, data: UpdateDatabaseRequest) {
  return unwrap<void>(request.put(`/connections/${connectionId}/databases/${databaseName}`, data));
}

export function dropDatabase(connectionId: string, databaseName: string) {
  return unwrap<void>(request.delete(`/connections/${connectionId}/databases/${databaseName}`, { params: { confirm: true } }));
}

export function listProcedures(connectionId: string, databaseName: string) {
  return unwrap<Record<string, unknown>[]>(request.get(`/connections/${connectionId}/databases/${databaseName}/procedures`));
}

export function listFunctions(connectionId: string, databaseName: string) {
  return unwrap<Record<string, unknown>[]>(request.get(`/connections/${connectionId}/databases/${databaseName}/functions`));
}

export function listTriggers(connectionId: string, databaseName: string) {
  return unwrap<Record<string, unknown>[]>(request.get(`/connections/${connectionId}/databases/${databaseName}/triggers`));
}

export function listEvents(connectionId: string, databaseName: string) {
  return unwrap<Record<string, unknown>[]>(request.get(`/connections/${connectionId}/databases/${databaseName}/events`));
}
