# SQL Server 数据库开发设计

> `dbType`: `SQL_SERVER`  
> 状态：规划接入。只有完成本文验收后，才能在 `DbType.parseSupported` 和前端连接选项中正式开放。

## 1. 定位

SQL Server 是多数据库框架的第一类强差异验证库。它和 MySQL 在标识符、分页、自增、Schema、系统视图、数据类型、索引删除方式上都有差异，适合用来验证框架是否真的把数据库差异下沉到了 Adapter/Dialect/Mapper。

需要坚持：

- API 不新增 `/sqlserver/**` 路由。
- Service 不写 SQL Server 专属判断。
- 前端工作台不复制一套 SQL Server 页面。
- SQL Server 只新增适配层、方言层、Mapper/XML、类型校验和驱动配置。

## 2. 连接模块

开发内容：

- 增加 SQL Server JDBC Driver 依赖。
- 实现 `SqlServerDialect.driverClassName()`。
- 实现 `SqlServerDialect.buildJdbcUrl(host, port)`。
- 创建 `SqlServerAdapter`。
- 在 `DbAdapterFactory` 注入并注册。
- 在验收完成后开放 `DbType.SQL_SERVER`。

建议驱动：

```text
com.microsoft.sqlserver:mssql-jdbc
```

JDBC URL 方向：

```text
jdbc:sqlserver://{host}:{port};encrypt=false;trustServerCertificate=true
```

复用内容：

- `ConnectionController`
- `ConnectionServiceImpl`
- `ConnectionRegistry`
- `ConnectionContext`
- `DynamicSqlSessionFactoryBuilder`
- 前端连接页主流程

SQL Server 差异：

- 默认端口 `1433`。
- 连接参数中需要考虑加密证书。
- 用户可能连接实例名，后续可扩展 `instanceName`。

## 3. 元数据模块

开发内容：

- 查询数据库列表。
- 查询 Schema 列表或默认使用 `dbo`。
- 查询表列表。
- 查询字段列表。
- 查询主键。
- 查询表注释。
- 查询视图、索引、过程、函数、触发器。

推荐数据来源：

```text
sys.databases
sys.schemas
sys.tables
sys.columns
sys.types
sys.indexes
sys.index_columns
sys.key_constraints
sys.views
sys.sql_modules
sys.objects
INFORMATION_SCHEMA.TABLES
INFORMATION_SCHEMA.COLUMNS
```

复用内容：

- `DatabaseVO`
- `TableVO`
- `ColumnVO`
- `IndexVO`
- `ViewVO`
- `DbAdapter` 元数据方法签名

SQL Server 差异：

- “数据库”和“Schema”不是同一个概念。
- 当前 API 的 `schemaName` 在 SQL Server 中建议先解释为数据库名，内部默认 Schema 使用 `dbo`。
- 后续如果要支持多 Schema，需要在 API 或内部上下文中增加 `catalogName/schemaName` 区分。
- 系统库需要过滤：`master`、`model`、`msdb`、`tempdb`。

## 4. Database/Schema 管理模块

开发内容：

- 列出数据库。
- 创建数据库。
- 删除数据库。
- 修改数据库属性先不作为第一期强制项。

SQL 方向：

```sql
CREATE DATABASE [db_name];
DROP DATABASE [db_name];
```

复用内容：

- `DatabaseController`
- `DatabaseServiceImpl`
- `CreateDatabaseRequest`
- `UpdateDatabaseRequest`

SQL Server 差异：

- `ALTER DATABASE` 能力复杂，字符集概念和 MySQL 不同，第一期不建议复用 MySQL 的 charset/collation 修改语义。
- 删除数据库前可能需要处理连接占用，必要时提示用户手动断开。
- `dbo` 是常见默认 Schema，不应把 MySQL 的数据库名等价为 Schema。

## 5. 表结构模块

开发内容：

- 创建表。
- 删除表。
- 修改表名。
- 新增字段。
- 删除字段。
- 修改字段。
- 读取表结构。
- 表注释可通过扩展属性实现，第一期可只读或暂缓编辑。

SQL Server DDL 方向：

```sql
CREATE TABLE [dbo].[table_name] (
  [id] BIGINT IDENTITY(1,1) NOT NULL,
  [name] NVARCHAR(100) NOT NULL,
  CONSTRAINT [PK_table_name] PRIMARY KEY ([id])
);
```

字段类型建议白名单：

```text
int
bigint
decimal
float
nvarchar
varchar
nchar
char
text
ntext
date
datetime
datetime2
time
bit
uniqueidentifier
```

复用内容：

- `TableController`
- `TableServiceImpl`
- `CreateTableRequest`
- `UpdateTableRequest`
- `TableOperation`
- `ColumnDefinition`
- `TableVO`
- `ColumnVO`

SQL Server 差异：

- 标识符使用方括号：`[name]`。
- 自增使用 `IDENTITY(1,1)`。
- 修改字段使用 `ALTER TABLE ... ALTER COLUMN`。
- 重命名表建议使用 `sp_rename`。
- 表注释和字段注释通过 `sp_addextendedproperty` / `sp_updateextendedproperty`。
- 没有 `ENGINE=InnoDB`。

## 6. 行数据 CRUD 模块

开发内容：

- 分页查询行数据。
- 新增行。
- 根据主键修改行。
- 根据主键删除行。
- 无主键表暂不支持单行修改和删除。

SQL 方向：

```sql
SELECT * FROM [dbo].[table_name]
ORDER BY (SELECT NULL)
OFFSET #{offset} ROWS FETCH NEXT #{limit} ROWS ONLY;
```

复用内容：

- `DataController`
- `DataServiceImpl`
- `RowCreateRequest`
- `RowUpdateRequest`
- `RowDeleteRequest`
- `PageResult`
- 前端数据表格组件

SQL Server 差异：

- `OFFSET/FETCH` 必须有 `ORDER BY`。
- 不建议直接使用 `SELECT *` 长期保留，后续可按字段列表生成查询。
- `BIT` 类型入参要处理 `true/false`、`1/0`。
- 字符串默认推荐 `NVARCHAR`，避免中文乱码。

## 7. 索引模块

开发内容：

- 查询索引列表。
- 创建普通索引。
- 创建唯一索引。
- 删除索引。
- 展示主键索引。

SQL 方向：

```sql
CREATE INDEX [idx_name] ON [dbo].[table_name] ([col_name]);
CREATE UNIQUE INDEX [idx_name] ON [dbo].[table_name] ([col_name]);
DROP INDEX [idx_name] ON [dbo].[table_name];
```

复用内容：

- `IndexController`
- `IndexServiceImpl`
- `CreateIndexRequest`
- `IndexVO`

SQL Server 差异：

- 主键约束不是普通索引删除流程。
- 聚集索引/非聚集索引是 SQL Server 特性，第一期可以只支持普通非聚集索引和唯一索引。

## 8. 视图模块

开发内容：

- 查询视图列表。
- 创建视图。
- 删除视图。
- 展示视图定义。

SQL 方向：

```sql
CREATE VIEW [dbo].[view_name] AS SELECT ...;
DROP VIEW [dbo].[view_name];
```

复用内容：

- `ViewController`
- `ViewServiceImpl`
- `CreateViewRequest`
- `ViewVO`

SQL Server 差异：

- 视图定义可从 `sys.sql_modules` 读取。
- `CREATE VIEW` 常要求作为批处理中的第一条语句，执行方式要单独处理。

## 9. SQL 编辑器模块

开发内容：

- 执行 SQL Server 查询和更新。
- 返回列信息、行数据、影响行数、耗时。
- 保存 SQL 历史。
- 拦截危险 SQL、多语句和不允许的管理命令。

复用内容：

- `SqlController`
- `SqlServiceImpl`
- `SqlValidator` 主流程
- `SqlHistoryStore`
- 前端 SQL 编辑器组件

SQL Server 差异：

- 支持 T-SQL 方言。
- 第一期开启普通查询、DML；高危命令如 `BACKUP`、`RESTORE`、`ALTER LOGIN` 默认禁用。
- 后续可支持 `sp_helptext`、执行计划、`TOP` 快捷改写。

## 10. 导入导出模块

开发内容：

- 导出建库 SQL。
- 导出建表 SQL。
- 导出 INSERT 数据。
- 导出结构加数据。

复用内容：

- `DatabaseExportService` 的编排。
- `DatabaseExportFile`。
- 下载接口和前端交互。

SQL Server 差异：

- 字符串建议输出为 `N'中文'`。
- 自增列导入可能需要 `SET IDENTITY_INSERT [table] ON/OFF`。
- 日期、bit、uniqueidentifier 需要专门格式化。
- `GO` 是客户端批处理分隔符，不是 JDBC SQL 语句；导出脚本可以包含，执行器不能直接当 SQL 发给 JDBC。

## 11. 数据库对象浏览模块

开发内容：

- 只读展示存储过程。
- 只读展示函数。
- 只读展示触发器。
- 只读展示视图定义。

复用内容：

- 前端树节点和详情区域。
- `DbAdapter` 对象浏览方法签名。

SQL Server 差异：

- 过程、函数、触发器统一可从 `sys.objects` 和 `sys.sql_modules` 获取。
- MySQL 的事件概念不能直接复用，SQL Server 可暂不显示事件，或映射为 SQL Agent Job 但第一期不建议做。

## 12. 安全校验模块

开发内容：

- SQL Server 标识符校验。
- SQL Server 字段类型校验。
- 危险操作二次确认。
- SQL 编辑器命令限制。

复用内容：

- `SqlIdentifierValidator` 基础校验。
- `SqlValidator` 主流程。
- `BizException`。
- Service 层 confirm 流程。

SQL Server 专属：

- 新增 `SqlServerTypeValidator`。
- `SqlServerDialect.quoteIdentifier` 使用 `[]`，并处理 `]` 转义或直接禁止。

## 13. 其他可复用代码模块

必须复用：

- Controller、Service、DTO、VO。
- 前端工作台、表格、树、SQL 编辑器。
- `ConnectionContext`、`ConnectionRegistry`。
- `DbFeature`、`DbType`、`DbAdapter`、`DbDialect`。
- `DatabaseExportService` 的导出编排。

必须新增：

- `SqlServerAdapter`
- `SqlServerDialect`
- `SqlServerTypeValidator`
- SQL Server Mapper 接口和 XML
- SQL Server JDBC Driver

不能复用 MySQL 的内容：

- `MySqlAdapter`
- `MySqlDialect`
- `MysqlTypeValidator`
- MySQL `information_schema` 查询
- 反引号、`AUTO_INCREMENT`、`LIMIT/OFFSET`、`ENGINE=InnoDB`

## 14. 开发文件清单

建议新增：

```text
src/main/java/com/example/webmysql/db/sqlserver/SqlServerAdapter.java
src/main/java/com/example/webmysql/db/sqlserver/SqlServerDialect.java
src/main/java/com/example/webmysql/security/SqlServerTypeValidator.java
src/main/java/com/example/webmysql/mapper/sqlserver/SqlServerDatabaseMapper.java
src/main/java/com/example/webmysql/mapper/sqlserver/SqlServerTableMapper.java
src/main/java/com/example/webmysql/mapper/sqlserver/SqlServerDataMapper.java
src/main/java/com/example/webmysql/mapper/sqlserver/SqlServerIndexMapper.java
src/main/java/com/example/webmysql/mapper/sqlserver/SqlServerViewMapper.java
src/main/resources/mapper/sqlserver/SqlServerDatabaseMapper.xml
src/main/resources/mapper/sqlserver/SqlServerTableMapper.xml
src/main/resources/mapper/sqlserver/SqlServerDataMapper.xml
src/main/resources/mapper/sqlserver/SqlServerIndexMapper.xml
src/main/resources/mapper/sqlserver/SqlServerViewMapper.xml
```

需要修改：

```text
pom.xml
src/main/java/com/example/webmysql/db/DbAdapterFactory.java
src/main/java/com/example/webmysql/db/DbType.java
frontend/src/views/ConnectionView.vue
frontend/src/types/connection.ts
```

## 15. 验收清单

- 能连接 SQL Server。
- 能列出数据库并过滤系统库。
- 能创建和删除数据库。
- 能列出 `dbo` 下的表、字段、主键。
- 能创建表、修改表、删除表。
- 能分页查询行数据。
- 能新增、修改、删除行。
- 能查询、新建、删除普通索引和唯一索引。
- 能查询、新建、删除视图。
- SQL 编辑器能执行查询和 DML。
- 导出脚本符合 T-SQL。
- 对象浏览能展示过程、函数、触发器。
- 不支持的 MySQL 特性必须明确提示，而不是假装成功。
