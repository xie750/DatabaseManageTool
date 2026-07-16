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
