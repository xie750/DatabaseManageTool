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

export async function exportDatabase(connectionId: string, databaseName: string) {
  const response = await request.get<Blob>(`/connections/${connectionId}/databases/${databaseName}/export`, {
    responseType: 'blob',
    timeout: 0
  });
  const contentType = String(response.headers['content-type'] || '');
  if (contentType.includes('application/json')) {
    const text = await response.data.text();
    try {
      const body = JSON.parse(text) as { message?: string };
      throw new Error(body.message || '导出失败');
    } catch (error) {
      if (error instanceof SyntaxError) {
        throw new Error(text || '导出失败');
      }
      if (error instanceof Error) {
        throw error;
      }
      throw new Error(text || '导出失败');
    }
  }
  const disposition = response.headers['content-disposition'];
  const filename = parseDownloadFilename(disposition) || `${databaseName}.sql`;
  const blob = new Blob([response.data], { type: 'application/sql;charset=utf-8' });
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = filename;
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
  URL.revokeObjectURL(url);
}

export function listProcedures(connectionId: string, databaseName: string) {
  return unwrap<Record<string, unknown>[]>(request.get(`/connections/${connectionId}/databases/${databaseName}/procedures`));
}

export function listFunctions(connectionId: string, databaseName: string) {
  return unwrap<Record<string, unknown>[]>(request.get(`/connections/${connectionId}/databases/${databaseName}/functions`));
}

export interface CreateFunctionRequest {
  functionName: string;
  functionDefinition: string;
}

export function createFunction(connectionId: string, databaseName: string, data: CreateFunctionRequest) {
  return unwrap<void>(request.post(`/connections/${connectionId}/databases/${databaseName}/functions`, data));
}

export function dropFunction(connectionId: string, databaseName: string, functionName: string) {
  return unwrap<void>(request.delete(`/connections/${connectionId}/databases/${databaseName}/functions/${functionName}`, { params: { confirm: true } }));
}

export function listTriggers(connectionId: string, databaseName: string) {
  return unwrap<Record<string, unknown>[]>(request.get(`/connections/${connectionId}/databases/${databaseName}/triggers`));
}

export function listEvents(connectionId: string, databaseName: string) {
  return unwrap<Record<string, unknown>[]>(request.get(`/connections/${connectionId}/databases/${databaseName}/events`));
}

function parseDownloadFilename(disposition?: string) {
  if (!disposition) return '';

  const encoded = disposition.match(/filename\*=UTF-8''([^;]+)/i)?.[1];
  if (encoded) {
    try {
      return decodeURIComponent(encoded);
    } catch {
      return encoded;
    }
  }

  return disposition.match(/filename="?([^"]+)"?/i)?.[1] || '';
}
