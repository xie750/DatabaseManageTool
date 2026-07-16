export interface ConnectionRequest {
  dbType: 'MYSQL' | 'SQL_SERVER' | 'DM';
  host: string;
  port: number;
  username: string;
  password: string;
}

export interface ConnectionVO {
  connectionId: string;
  connectionKey: string;
  dbType: 'MYSQL' | 'SQL_SERVER' | 'DM';
  host: string;
  port: number;
  username: string;
  supportedFeatures: string[];
}
