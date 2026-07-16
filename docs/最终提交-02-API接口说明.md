# API 接口说明

本文档汇总后端主要接口，便于本地访问和验收。后端启动后，完整接口详情可通过 Swagger 页面查看。

## 访问入口

- 后端地址：`http://localhost:8080`
- Swagger UI：`http://localhost:8080/swagger-ui/index.html`
- OpenAPI JSON：`http://localhost:8080/v3/api-docs`
- 统一前缀：`/api`

## 通用响应

普通 JSON 接口统一返回 `ApiResponse<T>`：

```json
{
  "code": 200,
  "message": "操作成功",
  "data": {}
}
```

导出类接口直接返回文件流，例如数据库 SQL 导出接口。

## 连接管理

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | `/api/connections/test` | 测试数据库连接 |
| POST | `/api/connections` | 创建并保存运行期连接 |
| DELETE | `/api/connections/{connectionId}` | 关闭连接 |

连接请求主要包含数据库类型、主机、端口、用户名、密码、数据库名等信息。当前支持 `MYSQL`、`SQL_SERVER`、`DM`。

## 数据库管理

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/connections/{connectionId}/databases` | 查询数据库列表 |
| POST | `/api/connections/{connectionId}/databases` | 创建数据库 |
| PUT | `/api/connections/{connectionId}/databases/{databaseName}` | 修改数据库配置 |
| DELETE | `/api/connections/{connectionId}/databases/{databaseName}?confirm=true` | 删除数据库 |
| GET | `/api/connections/{connectionId}/databases/{databaseName}/export` | 导出数据库 SQL |
| GET | `/api/connections/{connectionId}/databases/{databaseName}/procedures` | 查询存储过程 |
| GET | `/api/connections/{connectionId}/databases/{databaseName}/functions` | 查询函数 |
| POST | `/api/connections/{connectionId}/databases/{databaseName}/functions` | 创建函数 |
| DELETE | `/api/connections/{connectionId}/databases/{databaseName}/functions/{functionName}?confirm=true` | 删除函数 |
| GET | `/api/connections/{connectionId}/databases/{databaseName}/triggers` | 查询触发器 |
| GET | `/api/connections/{connectionId}/databases/{databaseName}/events` | 查询事件 |

## 表、数据、索引和视图

| 模块 | 方法 | 路径 | 说明 |
| --- | --- | --- | --- |
| 表 | GET | `/api/connections/{connectionId}/databases/{databaseName}/tables` | 查询表列表 |
| 表 | GET | `/api/connections/{connectionId}/databases/{databaseName}/tables/{tableName}` | 查询表详情 |
| 表 | POST | `/api/connections/{connectionId}/databases/{databaseName}/tables` | 创建表 |
| 表 | PUT | `/api/connections/{connectionId}/databases/{databaseName}/tables/{tableName}` | 修改表结构 |
| 表 | DELETE | `/api/connections/{connectionId}/databases/{databaseName}/tables/{tableName}?confirm=true` | 删除表 |
| 数据 | GET | `/api/connections/{connectionId}/databases/{databaseName}/tables/{tableName}/rows?page=1&pageSize=20` | 分页查询表数据 |
| 数据 | POST | `/api/connections/{connectionId}/databases/{databaseName}/tables/{tableName}/rows` | 新增行 |
| 数据 | PUT | `/api/connections/{connectionId}/databases/{databaseName}/tables/{tableName}/rows` | 修改行 |
| 数据 | DELETE | `/api/connections/{connectionId}/databases/{databaseName}/tables/{tableName}/rows` | 删除行 |
| 索引 | GET | `/api/connections/{connectionId}/databases/{databaseName}/tables/{tableName}/indexes` | 查询索引 |
| 索引 | POST | `/api/connections/{connectionId}/databases/{databaseName}/tables/{tableName}/indexes` | 创建索引 |
| 索引 | DELETE | `/api/connections/{connectionId}/databases/{databaseName}/tables/{tableName}/indexes/{indexName}?confirm=true` | 删除索引 |
| 视图 | GET | `/api/connections/{connectionId}/databases/{databaseName}/views` | 查询视图 |
| 视图 | POST | `/api/connections/{connectionId}/databases/{databaseName}/views` | 创建视图 |
| 视图 | DELETE | `/api/connections/{connectionId}/databases/{databaseName}/views/{viewName}?confirm=true` | 删除视图 |

## 表结构请求说明

创建表时，前端不会在每次新增字段、删除字段或修改字段属性时立即请求后端，而是先在页面本地维护一份响应式表单数据：

- 表名、表备注保存在 `tableForm.tableName`、`tableForm.comment`。
- 字段列表保存在 `tableForm.columns`。
- 点击“添加字段”只是在前端数组中追加一条默认字段。
- 点击“删除字段”只是在前端数组中移除对应字段。
- 点击“创建”时，才把整份 `CreateTableRequest` 提交到 `POST /tables`。

修改表结构时也不是把整个表结构直接覆盖到后端，而是前端先对比原始结构和当前编辑结果，生成 `ADD_COLUMN`、`DROP_COLUMN`、`MODIFY_COLUMN`、`RENAME_TABLE`、`SET_COMMENT` 等操作列表，再提交到 `PUT /tables/{tableName}`。后端逐条校验并交给数据库适配层执行。

## SQL 编辑器

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | `/api/connections/{connectionId}/sql/execute` | 执行 SQL 并返回结果 |
| GET | `/api/connections/{connectionId}/sql/history` | 查询执行历史 |
| DELETE | `/api/connections/{connectionId}/sql/history` | 清空执行历史 |
| GET | `/api/connections/{connectionId}/databases/{databaseName}/saved-queries` | 查询收藏 SQL |
| POST | `/api/connections/{connectionId}/databases/{databaseName}/saved-queries` | 新增收藏 SQL |
| PUT | `/api/connections/{connectionId}/databases/{databaseName}/saved-queries/{queryId}` | 修改收藏 SQL |
| DELETE | `/api/connections/{connectionId}/databases/{databaseName}/saved-queries/{queryId}` | 删除收藏 SQL |

## 进阶功能补充说明

- 视图编辑：前端在对象编辑器中打开已有视图，修改定义 SQL 后保存。保存时会弹出二次确认，并采用“删除旧视图，再创建新视图”的方式兼容 MySQL、SQL Server 等不同方言。
- 索引编辑：普通索引、唯一索引和全文索引支持编辑索引名、索引类型和字段列表。保存时同样先确认，再删除旧索引并创建新索引。
- 主键索引：主键索引由表结构中的字段主键配置维护，不在索引模块直接删除或重建，避免破坏表约束。
- 表结构修改：前端会对比字段类型、长度、精度、小数位、主键、自增、可空、默认值、备注等属性，生成差异操作后提交后端。

## 本地访问说明

1. 先运行 `mvn spring-boot:run` 启动后端。
2. 打开 Swagger UI 查看接口参数和返回结构。
3. 前端开发时运行 `npm run dev`，页面请求会通过 Vite `/api` 代理转发到后端。
