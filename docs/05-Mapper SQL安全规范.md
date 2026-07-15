# 05-Mapper SQL安全规范

## 1. 核心原则

本项目的 SQL 安全重点是防止动态库名、表名、字段名造成 SQL 注入。

当前文档中的 SQL 示例以 MySQL 为第一版实现目标。后续接入达梦等数据库时，不能直接复用 MySQL 的反引号、`information_schema`、`ENGINE = InnoDB`、`LIMIT OFFSET` 等语法，应在对应数据库的 Adapter/Dialect 中单独实现。

必须遵守：

- SQL 只写在 Mapper 层。
- 普通值一律使用 `#{}`。
- `${}` 只能用于后端校验后的安全 SQL 标识符。
- 不允许执行前端传入的任意 SQL。
- 删除和修改必须二次确认。

## 2. `#{}` 和 `${}` 的边界

必须使用 `#{}`：

- 字段值
- 主键值
- 查询条件值
- 分页参数
- 表备注
- 字段备注
- 字符集、排序规则

允许使用 `${}`：

- 安全数据库名，例如 `` `demo_db` ``
- 安全表名，例如 `` `user` ``
- 安全全表名，例如 `` `demo_db`.`user` ``
- 后端生成的字段列表片段
- 后端生成的 `SET` 片段

禁止写法：

```xml
WHERE username = '${username}'
${rawSql}
ORDER BY ${frontInput}
```

## 3. 标识符校验规则

数据库名、表名、字段名必须符合：

```text
^[A-Za-z_][A-Za-z0-9_]{0,63}$
```

禁止：

- 空格
- 分号
- 单引号
- 双引号
- 反引号
- SQL 注释符
- 括号
- 运算符

安全包装：

```java
public static String quoteIdentifier(String name) {
    if (!name.matches("^[A-Za-z_][A-Za-z0-9_]{0,63}$")) {
        throw new BizException("非法 SQL 标识符");
    }
    return "`" + name + "`";
}
```

多数据库预留要求：

- MySQL 第一版可以使用反引号包装。
- 达梦等数据库后续应通过 `DbDialect.quoteIdentifier` 单独实现标识符包装。
- Service 不应直接写死反引号，避免后续扩展时大范围修改。

全表名：

```java
String fullTableName = quoteIdentifier(databaseName) + "." + quoteIdentifier(tableName);
```

## 4. 字段类型白名单

当前版本只支持常用类型：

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

字段类型必须由后端校验，不能直接使用前端传来的任意字符串。

## 5. 数据库 SQL 示例

查询数据库：

```xml
<select id="listDatabases" resultType="com.example.webmysql.vo.DatabaseVO">
    SELECT
        SCHEMA_NAME AS name,
        DEFAULT_CHARACTER_SET_NAME AS charsetName,
        DEFAULT_COLLATION_NAME AS collationName
    FROM information_schema.SCHEMATA
    WHERE SCHEMA_NAME NOT IN ('information_schema', 'mysql', 'performance_schema', 'sys')
    ORDER BY SCHEMA_NAME
</select>
```

创建数据库：

```xml
<update id="createDatabase">
    CREATE DATABASE ${databaseName}
    DEFAULT CHARACTER SET #{charset}
    COLLATE #{collation}
</update>
```

说明：

- `${databaseName}` 必须是后端包装后的安全名称。
- `charset` 和 `collation` 必须先通过白名单校验。

## 6. 数据表 SQL 示例

查询表：

```xml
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
```

创建表：

```xml
<update id="createTable">
    CREATE TABLE ${fullTableName} (
        ${columnsSql}
    )
    ENGINE = InnoDB
    DEFAULT CHARSET = utf8mb4
    COMMENT = #{comment}
</update>
```

说明：

- `${columnsSql}` 必须由 Service 根据字段配置生成。
- 不能直接使用前端传来的字段 SQL。

## 7. 表数据 SQL 示例

分页查询：

```xml
<select id="pageRows" resultType="map">
    SELECT *
    FROM ${fullTableName}
    LIMIT #{limit} OFFSET #{offset}
</select>
```

新增：

```xml
<insert id="insertRow">
    INSERT INTO ${fullTableName} (${columnsSql})
    VALUES (${valuesSql})
</insert>
```

`valuesSql` 示例：

```text
#{row.username}, #{row.age}
```

修改：

```xml
<update id="updateRowByPk">
    UPDATE ${fullTableName}
    SET ${setSql}
    WHERE ${pkName} = #{pkValue}
</update>
```

`setSql` 示例：

```text
`username` = #{row.username}, `age` = #{row.age}
```

删除：

```xml
<delete id="deleteRowByPk">
    DELETE FROM ${fullTableName}
    WHERE ${pkName} = #{pkValue}
</delete>
```

## 8. 不使用 USE database 的规则

本项目 Mapper 层不依赖：

```sql
USE school_db;
```

原因：

- `USE` 会修改当前连接的默认数据库。
- 连接池复用连接时，默认数据库状态可能被上一个请求影响。
- Web 管理工具需要频繁切换数据库，显式完整库表名更安全。

因此，涉及具体数据表的 SQL 必须使用完整库表名：

```sql
SELECT *
FROM `school_db`.`student`
```

而不是：

```sql
USE school_db;
SELECT *
FROM `student`;
```

完整库表名由 Service 层生成：

```java
String fullTableName = quoteIdentifier(databaseName) + "." + quoteIdentifier(tableName);
```

Mapper 只接收已经安全包装后的 `fullTableName`。

## 9. 高危操作规则

必须二次确认：

- 删除数据库
- 修改数据库配置
- 删除数据表
- 修改表结构
- 修改表数据
- 删除表数据

后端判断：

```java
if (!Boolean.TRUE.equals(confirm)) {
    throw new BizException("请确认后再执行该操作");
}
```

## 10. 无主键表处理

当前版本规则：

- 查询数据：允许。
- 新增数据：允许。
- 修改数据：不允许。
- 删除数据：不允许。

原因：

没有主键时无法稳定定位唯一一行，容易误改或误删多条数据。
