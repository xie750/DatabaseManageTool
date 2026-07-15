export interface DatabaseVO {
  name: string;
  charsetName: string;
  collationName: string;
}

export interface CreateDatabaseRequest {
  databaseName: string;
  charset: string;
  collation: string;
}

export interface UpdateDatabaseRequest {
  charset: string;
  collation: string;
  confirm: boolean;
}
