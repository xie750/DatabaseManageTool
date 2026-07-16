# MySQL 数据库开发设计

> `dbType`: `MYSQL`  
> 状态：当前主实现数据库。后续所有数据库扩展都以 MySQL 的功能闭环作为基准，但不能把 MySQL 语法上移到 Service。

## 1. 定位

MySQL 是当前版本的首个可用数据库，需要承担两个角色：

- 作为实际可用的数据库管理能力。
- 作为多数据库框架的基准实现，验证 `DbAdapter`、`DbDialect`、动态连接、Mapper、前端工作台是否能闭环。

MySQL 文档不是要求其他数据库照抄 MySQL SQL，而是说明当前功能基线。

## 2. 连接模块

开发内容：

- 使用 `com.mysql.cj.jdbc.Driver`。
- JDBC URL 由 `MySqlDialect.buildJdbcUrl(host, port)` 生成。
- 默认参数包含字符集、时区、SSL、公钥获取配置。
- 连接成功后创建 `ConnectionContext`。
- `ConnectionContext` 保存 `connectionId`、`DbType.MYSQL`、`DataSource`、`SqlSessionFactory`、`MySqlAdapter`、能力列表。

复用内容：

- `ConnectionController`
- `ConnectionServiceImpl`
- `ConnectionRegistry`
- `DynamicSqlSessionFactoryBuilder`
- 前端连接表单主流程

MySQL 差异：

- 默认端口 `3306`。
- URL 需要 `serverTimezone=Asia/Shanghai`。
- 可考虑后续支持指定数据库名、SSL 开关、连接参数扩展。

## 3. 元数据模块

开发内容：

- 查询数据库列表。
- 查询表列表。
- 查询字段列表。
- 查询主键。
- 查询表注释。
- 查询视图、索引、过程、函数、触发器、事件。

主要数据来源：

```text
information_schema.SCHEMATA
information_schema.TABLES
information_schema.COLUMNS
information_schema.STATISTICS
information_schema.VIEWS
information_schema.ROUTINES
information_schema.TRIGGERS
information_schema.EVENTS
```

复用内容：

- `DatabaseVO`
- `TableVO`
- `ColumnVO`
- `IndexVO`
- `ViewVO`
- `DbAdapter` 元数据方法签名

MySQL 差异：

- 系统库需要过滤：`information_schema`、`mysql`、`performance_schema`、`sys`。
- 表、视图、函数、过程均可从 `information_schema` 读取。

## 4. Schema/Database 管理模块

开发内容：

- 列出数据库。
- 创建数据库。
- 修改字符集和排序规则。
- 删除数据库。

SQL 方向：

```sql
CREATE DATABASE `db_name` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
ALTER DATABASE `db_name` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
DROP DATABASE `db_name`;
```

安全要求：

- 数据库名必须通过 `SqlIdentifierValidator`。
- 字符集和排序规则必须通过白名单。
- 删除数据库必须要求 `confirm=true`。
- 系统库不允许删除。

复用内容：

- `DatabaseController`
- `DatabaseServiceImpl`
- `CreateDatabaseRequest`
- `UpdateDatabaseRequest`

## 5. 表结构模块

开发内容：

- 创建表。
- 删除表。
- 修改表名。
- 新增字段。
- 删除字段。
- 修改字段。
- 修改表注释。
- 读取表结构。

MySQL DDL 方向：

```sql
CREATE TABLE `db_name`.`table_name` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `name` VARCHAR(100) NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='table comment';
```

字段类型白名单：

```text
int
bigint
decimal
double
varchar
char
text
longtext
date
datetime
timestamp
time
boolean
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

MySQL 差异：

- 标识符使用反引号。
- 自增使用 `AUTO_INCREMENT`。
- 存储引擎可使用 `ENGINE=InnoDB`。
- 字段注释使用 `COMMENT`。
- 布尔类型可映射为 `BOOLEAN` 或 `TINYINT(1)`。

## 6. 行数据 CRUD 模块

开发内容：

- 分页查询行数据。
- 新增行。
- 根据主键修改行。
- 根据主键删除行。
- 无主键表暂不支持单行修改和删除。

SQL 方向：

```sql
SELECT * FROM `db_name`.`table_name` LIMIT #{limit} OFFSET #{offset};
INSERT INTO `db_name`.`table_name` (`a`, `b`) VALUES (#{row.a}, #{row.b});
UPDATE `db_name`.`table_name` SET `a` = #{row.a} WHERE `id` = #{primaryValue};
DELETE FROM `db_name`.`table_name` WHERE `id` = #{primaryValue};
```

复用内容：

- `DataController`
- `DataServiceImpl`
- `RowCreateRequest`
- `RowUpdateRequest`
- `RowDeleteRequest`
- `PageResult`
- 前端 `DataGrid`、`RowEditor`、`PaginationBar`

MySQL 差异：

- 分页使用 `LIMIT/OFFSET`。
- 表全名为 `` `schema`.`table` ``。
- 动态列名必须由 Dialect 引用后传入 Mapper。

## 7. 索引模块

开发内容：

- 查询索引列表。
- 创建普通索引。
- 创建唯一索引。
- 删除索引。
- 展示主键索引。

SQL 方向：

```sql
SHOW INDEX FROM `db_name`.`table_name`;
CREATE INDEX `idx_name` ON `db_name`.`table_name` (`col_name`);
CREATE UNIQUE INDEX `idx_name` ON `db_name`.`table_name` (`col_name`);
DROP INDEX `idx_name` ON `db_name`.`table_name`;
```

复用内容：

- `IndexController`
- `IndexServiceImpl`
- `CreateIndexRequest`
- `IndexVO`

MySQL 差异：

- 删除索引需要 `DROP INDEX index ON table`。
- 主键名通常显示为 `PRIMARY`。

## 8. 视图模块

开发内容：

- 查询视图列表。
- 创建视图。
- 删除视图。
- 展示视图定义。

SQL 方向：

```sql
CREATE VIEW `db_name`.`view_name` AS SELECT ...;
DROP VIEW `db_name`.`view_name`;
```

复用内容：

- `ViewController`
- `ViewServiceImpl`
- `CreateViewRequest`
- `ViewVO`

安全要求：

- 视图名走标识符校验。
- 视图定义需要限制危险语句，不能允许多语句注入。
- 删除视图必须要求 `confirm=true`。

## 9. SQL 编辑器模块

开发内容：

- 执行查询 SQL。
- 执行更新 SQL。
- 返回列信息、行数据、影响行数、执行耗时。
- 保存 SQL 历史。
- 拦截危险 SQL 或多语句。

复用内容：

- `SqlController`
- `SqlServiceImpl`
- `SqlValidator`
- `SqlHistoryStore`
- `SqlExecuteRequest`
- `SqlExecuteResponse`
- 前端 `SqlEditor`、`SqlResultPanel`、`SqlHistoryPanel`

MySQL 差异：

- SQL 方言为 MySQL。
- 后续可增加 `EXPLAIN`、格式化、只读模式。

## 10. 导入导出模块

开发内容：

- 导出数据库结构。
- 导出表结构。
- 导出表数据。
- 导出结构加数据。
- 生成可下载文件。

复用内容：

- `DatabaseExportService`
- `DatabaseExportFile`
- `DatabaseExportServiceImpl` 的通用编排可复用。

MySQL 差异：

- 建库、建表 SQL 使用 MySQL 方言。
- 字符串字面量转义使用 MySQL 规则。
- 布尔值、时间默认值按 MySQL 输出。

## 11. 数据库对象浏览模块

开发内容：

- 只读展示存储过程。
- 只读展示函数。
- 只读展示触发器。
- 只读展示事件。

复用内容：

- 前端树节点和对象详情展示。
- `DbAdapter` 中对象浏览方法签名。

MySQL 差异：

- 过程和函数来自 `information_schema.ROUTINES`。
- 触发器来自 `information_schema.TRIGGERS`。
- 事件来自 `information_schema.EVENTS`。

## 12. 安全校验模块

开发内容：

- 标识符校验。
- MySQL 字段类型校验。
- 字符集和排序规则校验。
- 危险操作二次确认。
- SQL 编辑器危险语句拦截。

复用内容：

- `SqlIdentifierValidator`
- `SqlValidator`
- `BizException`
- Controller/Service 中的 confirm 流程

MySQL 专属：

- `MysqlTypeValidator`
- `MysqlCharsetValidator`

## 13. 其他可复用代码模块

必须复用：

- Controller 全部复用。
- Service 主流程全部复用。
- DTO/VO 全部复用。
- 前端工作台、树、表格、编辑器全部复用。
- `ConnectionContext`、`ConnectionRegistry`、`DbFeature`、`DbType`、`DbAdapter`、`DbDialect` 复用。
- `DynamicSqlSessionFactoryBuilder` 原则上复用，只有 Mapper 路径隔离时再扩展。

不能复用到其他数据库：

- `MySqlAdapter`
- `MySqlDialect`
- `MysqlTypeValidator`
- `MysqlCharsetValidator`
- MySQL Mapper XML 中的 `information_schema` SQL
- 反引号、`AUTO_INCREMENT`、`ENGINE=InnoDB`、`LIMIT/OFFSET`

## 14. 开发文件清单

当前已有或应保持的文件：

```text
src/main/java/com/example/webmysql/db/mysql/MySqlAdapter.java
src/main/java/com/example/webmysql/db/mysql/MySqlDialect.java
src/main/java/com/example/webmysql/security/MysqlTypeValidator.java
src/main/java/com/example/webmysql/security/MysqlCharsetValidator.java
src/main/resources/mapper/*.xml
```

后续建议：

- 如果接入多个数据库后 Mapper XML 混杂，建议迁移 MySQL XML 到 `resources/mapper/mysql/`。
- 当前 `DatabaseMapper`、`TableMapper` 等通用命名实际是 MySQL 实现，后续新库不要继续复用这些 XML。

## 15. 验收清单

- 能连接 MySQL。
- 能列出用户数据库并过滤系统库。
- 能建库、改库、删库。
- 能建表、改表、删表。
- 能分页查询、新增、修改、删除行。
- 能查询、新建、删除索引。
- 能查询、新建、删除视图。
- SQL 编辑器能查询、更新、保存历史、拦截危险 SQL。
- 能导出结构和数据。
- 过程、函数、触发器、事件能只读展示。
- 所有动态标识符都经过 `quoteIdentifier`。
