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
