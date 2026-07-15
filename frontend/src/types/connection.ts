export interface ConnectionRequest {
  dbType: 'MYSQL';
  host: string;
  port: number;
  username: string;
  password: string;
}

export interface ConnectionVO {
  connectionId: string;
  host: string;
  port: number;
  username: string;
}
