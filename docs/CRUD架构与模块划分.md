# Web MySQL CRUD 管理工具架构与模块划分

## 1. 项目范围

当前版本只实现 MySQL 基础增删改查能力，不做视图、索引、达梦等其他数据库的具体实现。

但后端结构需要预留多数据库扩展点。第一版只提供 `MYSQL` 实现，后续如果接入达梦数据库，应通过新增达梦 Adapter/Dialect 的方式扩展，不应重写 Controller、Service、DTO、VO 和前端主流程。

多数据库预留设计详见：

```text
docs/07-多数据库扩展预留设计.md
```

保留功能：

- MySQL 动态连接与连接测试
- 数据库 CRUD：查询、新建、修改字符集/排序规则、删除
- 数据表 CRUD：查询、新建、修改表结构、删除
- 表数据 CRUD：分页查询、新增行、修改行、删除行
- 元数据读取：数据库列表、表列表、字段列表、主键信息
- 安全控制：SQL 标识符校验、危险操作二次确认、统一异常提示

暂不实现功能：

- 视图管理
- 索引管理
- 达梦、SQL Server、Oracle、PostgreSQL 等多数据库具体适配
- 任意 SQL 控制台
- 用户登录和权限系统

## 2. 总体架构

采用 Spring Boot 3 + Vue 3 前后端分离架构。后端必须严格按照三层架构设计，同时在 Service 与具体数据库访问实现之间预留数据库适配层：

```text
Vue3 前端
  ├─ 连接配置页面
  ├─ 数据库管理页面
  ├─ 数据表管理页面
  └─ 表数据管理页面
        │ HTTP/JSON
        ▼
Spring Boot 后端
  ├─ Controller 层：接收请求、参数校验、返回统一响应
  ├─ Service 层：业务逻辑、事务控制、安全校验、选择 DbAdapter
  ├─ DbAdapter/Dialect：屏蔽 MySQL、达梦等数据库差异
  └─ Mapper 层：统一编写当前数据库实现所需 SQL，执行数据库操作
        │ JDBC/MyBatis
        ▼
MySQL Server 第一版
```

后端调用链必须固定为：

```text
Controller -> Service -> DbAdapter -> Mapper/JDBC -> MySQL
```

核心原则：

- Controller 不允许写 SQL。
- Controller 不允许直接调用 Mapper。
- Service 不直接拼接数据库方言 SQL，只负责业务校验、参数整理、安全检查、事务控制和选择 Adapter。
- DbAdapter/Dialect 负责数据库差异，例如标识符引用、分页语法、字段类型映射、DDL 生成。
- Mapper 是当前数据库实现中允许出现 SQL 的业务访问层。
- 第一版 MySQL SQL 必须集中写在 MySQL Mapper 接口或 Mapper XML 中，便于统一审查。
- 字段值必须使用 `#{}` 或 `PreparedStatement` 参数绑定。
- 库名、表名、字段名属于 SQL 标识符，不能使用普通占位符，只能在 Service 层严格校验后，再传给 Mapper 使用。
- Mapper 中如确实需要 `${}` 注入库名、表名、字段名，必须只接收已经通过白名单校验并加反引号转义后的安全标识符。
- 后续接入达梦时，不允许把达梦分支散落在 Service 中，应新增达梦 Adapter/Dialect。

## 3. 后端三层架构设计

建议后端使用 Spring Boot 3 + MyBatis。MyBatis 负责 Mapper 层 SQL 管理，动态连接可以通过动态数据源或自定义 `SqlSessionTemplate` 实现，但业务结构仍然保持三层。

### 3.1 后端目录结构

```text
src/main/java/com/example/webmysql
  ├─ WebMysqlApplication.java
  ├─ common
  │   ├─ ApiResponse.java
  │   ├─ PageResult.java
  │   ├─ BizException.java
  │   └─ GlobalExceptionHandler.java
  ├─ config
  │   ├─ MyBatisConfig.java
  │   └─ DynamicDataSourceConfig.java
  ├─ controller
  │   ├─ ConnectionController.java
  │   ├─ DatabaseController.java
  │   ├─ TableController.java
  │   └─ DataController.java
  ├─ service
  │   ├─ ConnectionService.java
  │   ├─ DatabaseService.java
  │   ├─ TableService.java
  │   ├─ DataService.java
  │   └─ impl
  │       ├─ ConnectionServiceImpl.java
  │       ├─ DatabaseServiceImpl.java
  │       ├─ TableServiceImpl.java
  │       └─ DataServiceImpl.java
  ├─ mapper
  │   ├─ ConnectionMapper.java
  │   ├─ DatabaseMapper.java
  │   ├─ TableMapper.java
  │   ├─ DataMapper.java
  │   └─ MetadataMapper.java
  ├─ dto
  │   ├─ connection
  │   ├─ database
  │   ├─ table
  │   └─ data
  ├─ vo
  │   ├─ DatabaseVO.java
  │   ├─ TableVO.java
  │   ├─ ColumnVO.java
  │   └─ RowVO.java
  └─ security
      ├─ SqlIdentifierValidator.java
      ├─ MysqlTypeValidator.java
      └─ SafeSqlName.java
```

Mapper XML 建议放在：

```text
src/main/resources/mapper
  ├─ ConnectionMapper.xml
  ├─ DatabaseMapper.xml
  ├─ TableMapper.xml
  ├─ DataMapper.xml
  └─ MetadataMapper.xml
```

说明：

- `controller`、`service`、`mapper` 是核心三层。
- `dto`、`vo`、`common`、`config`、`security` 是辅助包，不作为额外业务层。
- `security` 只做 SQL 安全校验和安全名称包装，不直接访问数据库。

### 3.2 Controller 层

职责：

- 定义 REST API。
- 接收前端请求参数。
- 做基础格式校验，例如必填、页码范围、确认参数。
- 调用 Service。
- 返回统一响应格式。

禁止：

- 禁止写 SQL。
- 禁止拼接 SQL。
- 禁止直接操作 JDBC、DataSource、SqlSession。
- 禁止直接调用 Mapper。

示例调用关系：

```java
@RestController
@RequestMapping("/api/connections/{connectionId}/databases")
public class DatabaseController {

    private final DatabaseService databaseService;

    public DatabaseController(DatabaseService databaseService) {
        this.databaseService = databaseService;
    }

    @GetMapping
    public ApiResponse<List<DatabaseVO>> list(@PathVariable String connectionId) {
        return ApiResponse.ok(databaseService.listDatabases(connectionId));
    }
}
```

### 3.3 Service 层

职责：

- 处理业务逻辑。
- 校验连接是否存在。
- 校验数据库名、表名、字段名是否合法。
- 校验字段类型是否在白名单中。
- 处理危险操作二次确认。
- 组织事务。
- 调用 Mapper 完成数据库访问。
- 将 Mapper 返回结果转换为 VO。

禁止：

- 禁止在 Service 中散落复杂 SQL。
- 禁止绕过 Mapper 直接执行 SQL。
- 禁止把未校验的库名、表名、字段名传给 Mapper。

Service 层必须对动态 SQL 标识符做安全处理：

```java
String safeDatabaseName = SafeSqlName.database(databaseName);
String safeTableName = SafeSqlName.table(tableName);
databaseMapper.dropDatabase(safeDatabaseName);
```

`SafeSqlName` 的规则：

- 原始名称只允许字母、数字、下划线。
- 不能以数字开头。
- 长度限制为 1 到 64。
- 通过后统一包装为反引号形式，例如 `demo_db`。
- 不允许出现空格、分号、引号、反引号、注释符、括号等危险字符。

### 3.4 Mapper 层

Mapper 层是唯一 SQL 编写层。所有数据库、数据表、表数据的 CRUD SQL 都必须写在 Mapper 中。

职责：

- 编写规范 SQL。
- 执行查询、新增、修改、删除。
- 使用 MyBatis 参数绑定。
- 返回 Map、DTO 或 VO 所需的原始数据。

禁止：

- 禁止接收未经校验的 `${}` 参数。
- 禁止在 XML 中拼接前端原始输入。
- 禁止出现多语句执行，例如 `; DROP TABLE`。
- 禁止开放任意 SQL 执行接口。

Mapper 使用规则：

- 普通字段值使用 `#{value}`。
- 分页参数使用 `#{limit}`、`#{offset}`。
- 库名、表名、字段名只能使用已经安全包装过的 `${safeName}`。
- `${}` 只能用于安全标识符，不能用于普通值。
- 所有删除、修改 Mapper 方法必须由 Service 先校验 `confirm=true`。

### 3.5 数据库选择策略

用户连接成功后，后端连接的是整个 MySQL 服务，不是某一个固定数据库。

前端选择数据库时，只记录当前选中的数据库：

```text
currentDatabase = school_db
```

后端不建议执行：

```sql
USE school_db;
```

原因是 `USE database` 会改变当前 MySQL 连接的默认库，而 Web 项目中的连接可能被连接池复用。用户频繁切换数据库时，如果依赖连接默认库，可能出现请求上下文不清晰的问题。

本项目统一采用：

```text
选择数据库只是前端状态；
后续请求显式携带 databaseName；
Mapper SQL 使用完整库表名 `databaseName`.`tableName`。
```

示例：

```sql
SELECT *
FROM `school_db`.`student`
LIMIT #{limit} OFFSET #{offset}
```

这样每条 SQL 都能明确知道要操作哪个数据库下的哪张表。

## 4. Mapper SQL 设计规范

### 4.1 数据库管理 Mapper

`DatabaseMapper.java`

```java
public interface DatabaseMapper {
    List<DatabaseVO> listDatabases();

    int createDatabase(@Param("databaseName") String safeDatabaseName,
                       @Param("charset") String charset,
                       @Param("collation") String collation);

    int alterDatabase(@Param("databaseName") String safeDatabaseName,
                      @Param("charset") String charset,
                      @Param("collation") String collation);

    int dropDatabase(@Param("databaseName") String safeDatabaseName);
}
```

`DatabaseMapper.xml`

```xml
<mapper namespace="com.example.webmysql.mapper.DatabaseMapper">
    <select id="listDatabases" resultType="com.example.webmysql.vo.DatabaseVO">
        SELECT
            SCHEMA_NAME AS name,
            DEFAULT_CHARACTER_SET_NAME AS charsetName,
            DEFAULT_COLLATION_NAME AS collationName
        FROM information_schema.SCHEMATA
        WHERE SCHEMA_NAME NOT IN ('information_schema', 'mysql', 'performance_schema', 'sys')
        ORDER BY SCHEMA_NAME
    </select>

    <update id="createDatabase">
        CREATE DATABASE ${databaseName}
        DEFAULT CHARACTER SET #{charset}
        COLLATE #{collation}
    </update>

    <update id="alterDatabase">
        ALTER DATABASE ${databaseName}
        DEFAULT CHARACTER SET #{charset}
        COLLATE #{collation}
    </update>

    <update id="dropDatabase">
        DROP DATABASE ${databaseName}
    </update>
</mapper>
```

安全说明：

- `${databaseName}` 必须是 Service 层校验后的反引号安全名称，例如 `` `demo_db` ``。
- `charset` 和 `collation` 必须在 Service 层通过白名单校验，例如只允许 `utf8mb4`、`utf8mb4_general_ci`、`utf8mb4_unicode_ci`。

### 4.2 数据表管理 Mapper

`TableMapper.java`

```java
public interface TableMapper {
    List<TableVO> listTables(@Param("databaseName") String safeDatabaseName);

    List<ColumnVO> listColumns(@Param("databaseName") String databaseName,
                               @Param("tableName") String tableName);

    int createTable(@Param("fullTableName") String safeFullTableName,
                    @Param("columnsSql") String safeColumnsSql,
                    @Param("comment") String comment);

    int renameTable(@Param("oldFullTableName") String safeOldFullTableName,
                    @Param("newFullTableName") String safeNewFullTableName);

    int dropTable(@Param("fullTableName") String safeFullTableName);
}
```

`TableMapper.xml`

```xml
<mapper namespace="com.example.webmysql.mapper.TableMapper">
    <select id="listTables" resultType="com.example.webmysql.vo.TableVO">
        SELECT
            TABLE_NAME AS name,
            TABLE_COMMENT AS comment,
            TABLE_ROWS AS rowsCount,
            CREATE_TIME AS createTime,
            UPDATE_TIME AS updateTime
        FROM information_schema.TABLES
        WHERE TABLE_SCHEMA = #{databaseName}
          AND TABLE_TYPE = 'BASE TABLE'
        ORDER BY TABLE_NAME
    </select>

    <select id="listColumns" resultType="com.example.webmysql.vo.ColumnVO">
        SELECT
            COLUMN_NAME AS name,
            DATA_TYPE AS dataType,
            COLUMN_TYPE AS columnType,
            IS_NULLABLE AS nullable,
            COLUMN_KEY AS columnKey,
            EXTRA AS extra,
            COLUMN_DEFAULT AS defaultValue,
            COLUMN_COMMENT AS comment
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = #{databaseName}
          AND TABLE_NAME = #{tableName}
        ORDER BY ORDINAL_POSITION
    </select>

    <update id="createTable">
        CREATE TABLE ${fullTableName} (
            ${columnsSql}
        )
        ENGINE = InnoDB
        DEFAULT CHARSET = utf8mb4
        COMMENT = #{comment}
    </update>

    <update id="renameTable">
        RENAME TABLE ${oldFullTableName} TO ${newFullTableName}
    </update>

    <update id="dropTable">
        DROP TABLE ${fullTableName}
    </update>
</mapper>
```

安全说明：

- `listColumns` 使用 `#{}`，因为它查询的是 `information_schema` 字段值，不是 SQL 标识符。
- `${fullTableName}` 必须由 Service 层生成，例如 `` `demo_db`.`user` ``。
- `${columnsSql}` 必须由 Service 根据字段白名单生成，不能直接接收前端传入的 SQL 字符串。
- 字段类型必须通过 `MysqlTypeValidator` 白名单校验。

### 4.3 表数据管理 Mapper

`DataMapper.java`

```java
public interface DataMapper {
    List<Map<String, Object>> pageRows(@Param("fullTableName") String safeFullTableName,
                                       @Param("limit") int limit,
                                       @Param("offset") int offset);

    long countRows(@Param("fullTableName") String safeFullTableName);

    int insertRow(@Param("fullTableName") String safeFullTableName,
                  @Param("columnsSql") String safeColumnsSql,
                  @Param("valuesSql") String safeValuesSql,
                  @Param("row") Map<String, Object> row);

    int updateRowByPk(@Param("fullTableName") String safeFullTableName,
                      @Param("setSql") String safeSetSql,
                      @Param("pkName") String safePkName,
                      @Param("pkValue") Object pkValue,
                      @Param("row") Map<String, Object> row);

    int deleteRowByPk(@Param("fullTableName") String safeFullTableName,
                      @Param("pkName") String safePkName,
                      @Param("pkValue") Object pkValue);
}
```

`DataMapper.xml`

```xml
<mapper namespace="com.example.webmysql.mapper.DataMapper">
    <select id="pageRows" resultType="map">
        SELECT *
        FROM ${fullTableName}
        LIMIT #{limit} OFFSET #{offset}
    </select>

    <select id="countRows" resultType="long">
        SELECT COUNT(1)
        FROM ${fullTableName}
    </select>

    <insert id="insertRow">
        INSERT INTO ${fullTableName} (${columnsSql})
        VALUES (${valuesSql})
    </insert>

    <update id="updateRowByPk">
        UPDATE ${fullTableName}
        SET ${setSql}
        WHERE ${pkName} = #{pkValue}
    </update>

    <delete id="deleteRowByPk">
        DELETE FROM ${fullTableName}
        WHERE ${pkName} = #{pkValue}
    </delete>
</mapper>
```

安全说明：

- `${fullTableName}`、`${columnsSql}`、`${valuesSql}`、`${setSql}`、`${pkName}` 都必须由 Service 层根据真实表结构生成。
- `valuesSql` 不能拼接真实值，只能生成 `#{row.name}` 这种 MyBatis 参数占位符。
- `setSql` 不能拼接真实值，只能生成 `` `name` = #{row.name}, `age` = #{row.age} `` 这种形式。
- 新增和修改的数据值全部走 `#{}` 参数绑定。
- 修改和删除必须依赖主键；没有主键的表默认不开放行级修改和删除。

## 5. 安全校验设计

### 5.1 SQL 标识符校验

数据库名、表名、字段名统一使用如下规则：

```text
正则：^[A-Za-z_][A-Za-z0-9_]{0,63}$
```

禁止内容：

- 空格
- 分号
- 单引号、双引号、反引号
- SQL 注释符 `--`、`#`、`/* */`
- 括号
- 运算符
- 多级表达式

安全包装：

```java
public static String quoteIdentifier(String name) {
    if (!name.matches("^[A-Za-z_][A-Za-z0-9_]{0,63}$")) {
        throw new BizException("非法 SQL 标识符");
    }
    return "`" + name + "`";
}
```

全表名包装：

```java
String fullTableName = quoteIdentifier(databaseName) + "." + quoteIdentifier(tableName);
```

### 5.2 字段类型白名单

允许的字段类型建议先控制在常用范围：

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

字段长度、精度、默认值必须单独校验：

- `varchar` 长度范围：1 到 65535。
- `decimal` 精度范围：`decimal(1-65, 0-30)`。
- 数值类型默认值只能是合法数字。
- 时间类型默认值只允许合法时间字符串或 `CURRENT_TIMESTAMP`。
- 文本类型不建议设置默认值。

### 5.3 `${}` 与 `#{}` 使用边界

必须使用 `#{}` 的内容：

- 普通字段值
- 主键值
- 查询条件值
- 分页参数
- 表备注
- 字段备注
- 字符集和排序规则，前提是已做白名单校验

允许使用 `${}` 的内容：

- 已校验并反引号包装的数据库名
- 已校验并反引号包装的表名
- 已校验并反引号包装的字段名
- 由后端根据白名单生成的字段定义片段
- 由后端根据字段列表生成的 `SET` 片段

绝对禁止：

```xml
WHERE name = '${name}'
ORDER BY ${frontInput}
${rawSqlFromUser}
```

## 6. 前端模块划分

建议目录结构：

```text
src
  ├─ api
  │   ├─ request.ts
  │   ├─ connection.ts
  │   ├─ database.ts
  │   ├─ table.ts
  │   └─ data.ts
  ├─ router
  │   └─ index.ts
  ├─ stores
  │   ├─ connectionStore.ts
  │   └─ schemaStore.ts
  ├─ views
  │   ├─ ConnectionView.vue
  │   └─ WorkspaceView.vue
  ├─ components
  │   ├─ layout
  │   │   ├─ AppShell.vue
  │   │   └─ SidebarTree.vue
  │   ├─ database
  │   │   ├─ DatabaseToolbar.vue
  │   │   └─ DatabaseDialog.vue
  │   ├─ table
  │   │   ├─ TableList.vue
  │   │   ├─ TableDesigner.vue
  │   │   └─ ColumnEditor.vue
  │   └─ data
  │       ├─ DataGrid.vue
  │       └─ RowEditor.vue
  └─ types
      ├─ connection.ts
      ├─ database.ts
      ├─ table.ts
      └─ data.ts
```

前端页面布局：

```text
连接页
  └─ 填写 host、port、username、password，测试并进入工作台

工作台页
  ├─ 左侧：数据库/数据表树
  ├─ 顶部：当前连接、刷新、危险操作确认
  └─ 右侧主区域
      ├─ 数据库管理
      ├─ 表结构管理
      └─ 表数据管理
```

## 7. 功能模块清单

### 7.1 连接管理模块

后端：

- `POST /api/connections/test`：测试连接
- `POST /api/connections`：创建连接并返回 `connectionId`
- `DELETE /api/connections/{connectionId}`：关闭连接

后端三层对应：

- Controller：`ConnectionController`
- Service：`ConnectionService`、`ConnectionServiceImpl`
- Mapper：`ConnectionMapper`

前端：

- 连接表单
- 连接测试按钮
- 连接状态展示

### 7.2 数据库管理模块

后端：

- `GET /api/connections/{connectionId}/databases`：查询数据库列表
- `POST /api/connections/{connectionId}/databases`：创建数据库
- `PUT /api/connections/{connectionId}/databases/{databaseName}`：修改数据库字符集/排序规则
- `DELETE /api/connections/{connectionId}/databases/{databaseName}`：删除数据库

后端三层对应：

- Controller：`DatabaseController`
- Service：`DatabaseService`、`DatabaseServiceImpl`
- Mapper：`DatabaseMapper`

前端：

- 数据库列表
- 新建数据库弹窗
- 修改数据库配置弹窗
- 删除数据库二次确认

### 7.3 数据表管理模块

后端：

- `GET /api/connections/{connectionId}/databases/{databaseName}/tables`：查询表列表
- `GET /api/connections/{connectionId}/databases/{databaseName}/tables/{tableName}`：查询表结构
- `POST /api/connections/{connectionId}/databases/{databaseName}/tables`：创建表
- `PUT /api/connections/{connectionId}/databases/{databaseName}/tables/{tableName}`：修改表结构
- `DELETE /api/connections/{connectionId}/databases/{databaseName}/tables/{tableName}`：删除表

后端三层对应：

- Controller：`TableController`
- Service：`TableService`、`TableServiceImpl`
- Mapper：`TableMapper`、`MetadataMapper`

前端：

- 表列表
- 表结构详情
- 可视化建表表单
- 字段编辑器
- 删除表二次确认

### 7.4 表数据管理模块

后端：

- `GET /api/connections/{connectionId}/databases/{databaseName}/tables/{tableName}/rows`：分页查询数据
- `POST /api/connections/{connectionId}/databases/{databaseName}/tables/{tableName}/rows`：新增一行
- `PUT /api/connections/{connectionId}/databases/{databaseName}/tables/{tableName}/rows`：修改一行
- `DELETE /api/connections/{connectionId}/databases/{databaseName}/tables/{tableName}/rows`：删除一行

后端三层对应：

- Controller：`DataController`
- Service：`DataService`、`DataServiceImpl`
- Mapper：`DataMapper`、`MetadataMapper`

前端：

- 数据表格
- 分页器
- 新增行弹窗
- 编辑行弹窗
- 删除行二次确认

实现约束：

- 修改和删除行必须优先依赖主键。
- 如果表没有主键，默认提示“不支持可靠的行级修改/删除”。
- 查询数据支持分页，禁止一次性查询全表。

### 7.5 元数据模块

后端：

- 读取数据库字符集和排序规则。
- 读取表字段、类型、主键、自增、默认值、备注。
- 读取表数据总数。

后端三层对应：

- Controller：由 `DatabaseController`、`TableController`、`DataController` 按场景提供接口
- Service：由对应 Service 编排
- Mapper：`MetadataMapper`

前端：

- 左侧树刷新
- 表结构展示
- 建表/编辑表时的字段类型选项

## 8. 推荐开发顺序

1. 搭建 Spring Boot 3 后端和 Vue 3 前端基础工程。
2. 配置 MyBatis 和 Mapper XML 扫描。
3. 实现三层架构基础包：`controller`、`service`、`mapper`。
4. 实现统一返回、统一异常、SQL 标识符校验。
5. 实现连接测试和连接保持。
6. 实现数据库列表、新建、删除。
7. 实现表列表和表结构读取。
8. 实现可视化建表和删表。
9. 实现表数据分页查询。
10. 实现表数据新增、修改、删除。
11. 补充危险操作二次确认、安全校验和前端提示。
12. 整理 README、接口文档和运行说明。

## 9. 最小可交付版本

最小可交付版本只要保证下面流程完整可用：

```text
填写 MySQL 连接信息
  -> 连接成功
  -> 查看数据库列表
  -> 创建数据库
  -> 创建数据表
  -> 查看表结构
  -> 新增表数据
  -> 查询表数据
  -> 修改表数据
  -> 删除表数据
  -> 删除数据表
  -> 删除数据库
```

这条链路完成后，就满足“数据库、数据表、表数据基础增删改查”的核心要求。后端实现时必须保持 `Controller -> Service -> Mapper` 的严格三层调用关系。
