export interface ErColumnVO {
  id: string;
  name: string;
  dataType: string;
  nullable: boolean;
  primaryKey: boolean;
  foreignKey: boolean;
  autoIncrement: boolean;
  comment: string;
}

export interface ErTableVO {
  id: string;
  name: string;
  comment: string;
  rowsCount: number;
  width: number;
  collapsed: boolean;
  columns: ErColumnVO[];
}

export interface ErRelationVO {
  id: string;
  name: string;
  sourceTable: string;
  sourceColumn: string;
  targetTable: string;
  targetColumn: string;
  updateRule: string;
  deleteRule: string;
  relationType: 'PHYSICAL' | 'LOGICAL';
}

export interface ErModelVO {
  connectionId: string;
  database: string;
  tables: ErTableVO[];
  relations: ErRelationVO[];
}
