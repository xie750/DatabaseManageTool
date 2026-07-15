# 03-API接口设计

## 1. 通用响应格式

成功：

```json
{
  "code": 200,
  "message": "操作成功",
  "data": {}
}
```

失败：

```json
{
  "code": 400,
  "message": "参数不合法",
  "data": null
}
```

## 2. 连接管理接口

### 测试连接

```http
POST /api/connections/test
```

请求体：

```json
{
  "dbType": "MYSQL",
  "host": "127.0.0.1",
  "port": 3306,
  "username": "root",
  "password": "123456"
}
```

说明：

- 当前版本只支持 `MYSQL`。
- `dbType` 用于后续扩展达梦、Oracle、PostgreSQL 等数据库。
- 如果传入暂未支持的数据库类型，后端应返回明确错误，例如“当前数据库类型暂未支持”。

返回：

```json
{
  "code": 200,
  "message": "连接成功",
  "data": true
}
```

### 创建连接

```http
POST /api/connections
```

请求体同测试连接。

返回：

```json
{
  "code": 200,
  "message": "连接成功",
  "data": {
    "connectionId": "c_10001"
  }
}
```

### 关闭连接

```http
DELETE /api/connections/{connectionId}
```

## 3. 数据库管理接口

### 查询数据库列表

```http
GET /api/connections/{connectionId}/databases
```

返回：

```json
{
  "code": 200,
  "message": "查询成功",
  "data": [
    {
      "name": "demo_db",
      "charsetName": "utf8mb4",
      "collationName": "utf8mb4_general_ci"
    }
  ]
}
```

### 创建数据库

```http
POST /api/connections/{connectionId}/databases
```

请求体：

```json
{
  "databaseName": "demo_db",
  "charset": "utf8mb4",
  "collation": "utf8mb4_general_ci"
}
```

### 修改数据库

```http
PUT /api/connections/{connectionId}/databases/{databaseName}
```

请求体：

```json
{
  "charset": "utf8mb4",
  "collation": "utf8mb4_unicode_ci",
  "confirm": true
}
```

### 删除数据库

```http
DELETE /api/connections/{connectionId}/databases/{databaseName}?confirm=true
```

## 4. 数据表管理接口

### 查询表列表

```http
GET /api/connections/{connectionId}/databases/{databaseName}/tables
```

返回：

```json
{
  "code": 200,
  "message": "查询成功",
  "data": [
    {
      "name": "user",
      "comment": "用户表",
      "rowsCount": 10,
      "createTime": "2026-07-14 10:00:00",
      "updateTime": "2026-07-14 10:00:00"
    }
  ]
}
```

### 查询表结构

```http
GET /api/connections/{connectionId}/databases/{databaseName}/tables/{tableName}
```

返回：

```json
{
  "code": 200,
  "message": "查询成功",
  "data": {
    "tableName": "user",
    "columns": [
      {
        "name": "id",
        "dataType": "bigint",
        "columnType": "bigint",
        "primaryKey": true,
        "autoIncrement": true,
        "nullable": false,
        "defaultValue": null,
        "comment": "主键"
      }
    ]
  }
}
```

### 创建表

```http
POST /api/connections/{connectionId}/databases/{databaseName}/tables
```

请求体：

```json
{
  "tableName": "user",
  "comment": "用户表",
  "columns": [
    {
      "name": "id",
      "dataType": "bigint",
      "length": null,
      "primaryKey": true,
      "autoIncrement": true,
      "nullable": false,
      "defaultValue": null,
      "comment": "主键"
    },
    {
      "name": "username",
      "dataType": "varchar",
      "length": 50,
      "primaryKey": false,
      "autoIncrement": false,
      "nullable": false,
      "defaultValue": null,
      "comment": "用户名"
    }
  ]
}
```

### 删除表

```http
DELETE /api/connections/{connectionId}/databases/{databaseName}/tables/{tableName}?confirm=true
```

## 5. 表数据管理接口

### 分页查询数据

```http
GET /api/connections/{connectionId}/databases/{databaseName}/tables/{tableName}/rows?page=1&pageSize=20
```

返回：

```json
{
  "code": 200,
  "message": "查询成功",
  "data": {
    "page": 1,
    "pageSize": 20,
    "total": 1,
    "records": [
      {
        "id": 1,
        "username": "admin"
      }
    ]
  }
}
```

### 新增一行数据

```http
POST /api/connections/{connectionId}/databases/{databaseName}/tables/{tableName}/rows
```

请求体：

```json
{
  "row": {
    "username": "zhangsan",
    "age": 18
  }
}
```

### 修改一行数据

```http
PUT /api/connections/{connectionId}/databases/{databaseName}/tables/{tableName}/rows
```

请求体：

```json
{
  "primaryKey": "id",
  "primaryValue": 1,
  "row": {
    "username": "lisi",
    "age": 20
  },
  "confirm": true
}
```

### 删除一行数据

```http
DELETE /api/connections/{connectionId}/databases/{databaseName}/tables/{tableName}/rows
```

请求体：

```json
{
  "primaryKey": "id",
  "primaryValue": 1,
  "confirm": true
}
```
