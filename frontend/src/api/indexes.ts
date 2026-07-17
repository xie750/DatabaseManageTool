import { pathSegment, request, unwrap } from './request';

export interface IndexVO {
  indexName: string;
  indexType: string;
  columnName: string;
  ordinalPosition: number;
  unique: boolean;
}

export interface CreateIndexRequest {
  indexName: string;
  indexType: string;
  unique: boolean;
  columnNames: string[];
}

export function listIndexes(connectionId: string, databaseName: string, tableName: string) {
  return unwrap<IndexVO[]>(request.get(`/connections/${pathSegment(connectionId)}/databases/${pathSegment(databaseName)}/tables/${pathSegment(tableName)}/indexes`));
}

export function createIndex(connectionId: string, databaseName: string, tableName: string, data: CreateIndexRequest) {
  return unwrap<void>(request.post(`/connections/${pathSegment(connectionId)}/databases/${pathSegment(databaseName)}/tables/${pathSegment(tableName)}/indexes`, data));
}

export function dropIndex(connectionId: string, databaseName: string, tableName: string, indexName: string) {
  return unwrap<void>(request.delete(`/connections/${pathSegment(connectionId)}/databases/${pathSegment(databaseName)}/tables/${pathSegment(tableName)}/indexes/${pathSegment(indexName)}`, { params: { confirm: true } }));
}
