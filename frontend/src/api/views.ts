import { request, unwrap } from './request';

export interface ViewVO {
  name: string;
  definition: string;
  comment: string;
  characterSetName: string;
  collationName: string;
}

export interface CreateViewRequest {
  viewName: string;
  viewDefinition: string;
  comment?: string;
}

export function listViews(connectionId: string, databaseName: string) {
  return unwrap<ViewVO[]>(request.get(`/connections/${connectionId}/databases/${databaseName}/views`));
}

export function createView(connectionId: string, databaseName: string, data: CreateViewRequest) {
  return unwrap<void>(request.post(`/connections/${connectionId}/databases/${databaseName}/views`, data));
}

export function dropView(connectionId: string, databaseName: string, viewName: string) {
  return unwrap<void>(request.delete(`/connections/${connectionId}/databases/${databaseName}/views/${viewName}`, { params: { confirm: true } }));
}
