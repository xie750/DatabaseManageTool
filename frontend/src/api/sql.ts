import { pathSegment, request, unwrap } from './request';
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
  return unwrap<SqlExecuteResponse>(request.post(`/connections/${pathSegment(connectionId)}/sql/execute`, data));
}

export function getSqlHistory(connectionId: string) {
  return unwrap<SqlHistoryVO[]>(request.get(`/connections/${pathSegment(connectionId)}/sql/history`));
}

export function clearSqlHistory(connectionId: string) {
  return unwrap<void>(request.delete(`/connections/${pathSegment(connectionId)}/sql/history`));
}

export function listSavedQueries(connectionId: string, databaseName: string) {
  return unwrap<SavedQueryVO[]>(request.get(`/connections/${pathSegment(connectionId)}/databases/${pathSegment(databaseName)}/saved-queries`));
}

export function createSavedQuery(connectionId: string, databaseName: string, data: SaveQueryRequest) {
  return unwrap<SavedQueryVO>(request.post(`/connections/${pathSegment(connectionId)}/databases/${pathSegment(databaseName)}/saved-queries`, data));
}

export function updateSavedQuery(connectionId: string, databaseName: string, queryId: number, data: SaveQueryRequest) {
  return unwrap<SavedQueryVO>(request.put(`/connections/${pathSegment(connectionId)}/databases/${pathSegment(databaseName)}/saved-queries/${pathSegment(queryId)}`, data));
}

export function deleteSavedQuery(connectionId: string, databaseName: string, queryId: number) {
  return unwrap<void>(request.delete(`/connections/${pathSegment(connectionId)}/databases/${pathSegment(databaseName)}/saved-queries/${pathSegment(queryId)}`));
}
