import { request, unwrap } from './request';
import type {
  SqlExecuteRequest,
  SqlExecuteResponse,
  SqlHistoryVO
} from '../types/sql';

export type {
  SqlExecuteRequest,
  SqlExecuteResponse,
  SqlHistoryVO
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
