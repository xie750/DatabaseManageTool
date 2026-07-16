import { request, unwrap } from './request';
import type {
  SqlExecuteRequest,
  SqlExecuteResponse,
  SqlHistoryVO,
  SavedQueryVO,
  SaveQueryRequest
} from '../types/sql';

export type {
  SqlExecuteRequest,
  SqlExecuteResponse,
  SqlHistoryVO,
  SavedQueryVO,
  SaveQueryRequest
};

export function executeSql(connectionId: string, data: SqlExecuteRequest) {
  return unwrap<SqlExecuteResponse>(request.post(`/connections/${connectionId}/sql/execute`, data));
}

export function getSqlHistory(connectionId: string) {
  return unwrap<SqlHistoryVO[]>(request.get(`/connections/${connectionId}/sql/history`));
}

export function clearSqlHistory(connectionId: string) {
  return unwrap<void>(request.delete(`/connections/${connectionId}/sql/history`));
}

export function listSavedQueries(connectionId: string, databaseName: string) {
  return unwrap<SavedQueryVO[]>(request.get(`/connections/${connectionId}/databases/${databaseName}/saved-queries`));
}

export function createSavedQuery(connectionId: string, databaseName: string, data: SaveQueryRequest) {
  return unwrap<SavedQueryVO>(request.post(`/connections/${connectionId}/databases/${databaseName}/saved-queries`, data));
}

export function updateSavedQuery(connectionId: string, databaseName: string, queryId: number, data: SaveQueryRequest) {
  return unwrap<SavedQueryVO>(request.put(`/connections/${connectionId}/databases/${databaseName}/saved-queries/${queryId}`, data));
}

export function deleteSavedQuery(connectionId: string, databaseName: string, queryId: number) {
  return unwrap<void>(request.delete(`/connections/${connectionId}/databases/${databaseName}/saved-queries/${queryId}`));
}
