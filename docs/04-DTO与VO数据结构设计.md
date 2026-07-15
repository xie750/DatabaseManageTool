# 04-DTO与VO数据结构设计

## 1. 设计原则

DTO 用于接收前端请求，VO 用于返回前端展示。

```text
前端 JSON -> DTO -> Service -> Mapper -> VO -> 前端 JSON
```

本项目操作的是动态数据库和动态数据表，因此表数据行不使用固定实体类，统一使用：

```java
Map<String, Object>
```

## 2. 通用对象

### ApiResponse

```java
public class ApiResponse<T> {
    private Integer code;
    private String message;
    private T data;
}
```

### PageResult

```java
public class PageResult<T> {
    private Integer page;
    private Integer pageSize;
    private Long total;
    private List<T> records;
}
```

## 3. 连接 DTO/VO

### ConnectionRequest

```java
public class ConnectionRequest {
    private String dbType;
    private String host;
    private Integer port;
    private String username;
    private String password;
}
```

### ConnectionVO

```java
public class ConnectionVO {
    private String connectionId;
    private String host;
    private Integer port;
    private String username;
}
```

注意：

- 返回前端时不返回密码。
- `connectionId` 用于后续所有数据库操作。
- `dbType` 当前只支持 `MYSQL`，用于后续扩展达梦等数据库。

## 4. 数据库 DTO/VO

### CreateDatabaseRequest

```java
public class CreateDatabaseRequest {
    private String databaseName;
    private String charset;
    private String collation;
}
```

### UpdateDatabaseRequest

```java
public class UpdateDatabaseRequest {
    private String charset;
    private String collation;
    private Boolean confirm;
}
```

### DatabaseVO

```java
public class DatabaseVO {
    private String name;
    private String charsetName;
    private String collationName;
}
```

## 5. 数据表 DTO/VO

### CreateTableRequest

```java
public class CreateTableRequest {
    private String tableName;
    private String comment;
    private List<ColumnDefinition> columns;
}
```

### UpdateTableRequest

当前版本可以先只支持修改表名和表备注，字段复杂修改可后续扩展。

```java
public class UpdateTableRequest {
    private String newTableName;
    private String comment;
    private Boolean confirm;
}
```

### ColumnDefinition

```java
public class ColumnDefinition {
    private String name;
    private String dataType;
    private Integer length;
    private Integer precision;
    private Integer scale;
    private Boolean primaryKey;
    private Boolean autoIncrement;
    private Boolean nullable;
    private String defaultValue;
    private String comment;
}
```

### TableVO

```java
public class TableVO {
    private String name;
    private String comment;
    private Long rowsCount;
    private String createTime;
    private String updateTime;
}
```

### TableDetailVO

```java
public class TableDetailVO {
    private String tableName;
    private String comment;
    private List<ColumnVO> columns;
}
```

### ColumnVO

```java
public class ColumnVO {
    private String name;
    private String dataType;
    private String columnType;
    private Boolean primaryKey;
    private Boolean autoIncrement;
    private Boolean nullable;
    private String defaultValue;
    private String comment;
}
```

## 6. 表数据 DTO/VO

### RowCreateRequest

```java
public class RowCreateRequest {
    private Map<String, Object> row;
}
```

### RowUpdateRequest

```java
public class RowUpdateRequest {
    private String primaryKey;
    private Object primaryValue;
    private Map<String, Object> row;
    private Boolean confirm;
}
```

### RowDeleteRequest

```java
public class RowDeleteRequest {
    private String primaryKey;
    private Object primaryValue;
    private Boolean confirm;
}
```

### Row 查询返回

表数据查询不定义固定 VO，返回：

```java
PageResult<Map<String, Object>>
```

原因：

- 每张表字段不同。
- 字段数量和字段名由用户创建的数据表决定。
- 使用 `Map<String, Object>` 更适合动态表格渲染。

## 7. 字段命名约定

后端 Java 字段使用驼峰：

```text
databaseName
primaryValue
rowsCount
```

前端 JSON 也使用驼峰，减少转换成本。
