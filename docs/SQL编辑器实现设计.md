# SQL 编辑器实现设计文档

> 日期：2026-07-16
>
> 优先级：P0 — 核心功能
>
> 确认的设计决策：
> - SQL 编辑器仅允许 `SELECT` / `SHOW` / `DESCRIBE` / `EXPLAIN` 类查询语句
> - 无用户登录系统，`connectionId` 在内存中管理
> - 连接信息纯内存，不持久化
> - 达梦数据库暂不接入

---

## 一、功能边界与安全规则

### 1.1 允许的 SQL 类型

| 允许 | 示例 |
|------|------|
| `SELECT` | `SELECT * FROM user WHERE age > 18` |
| `SHOW` | `SHOW TABLES`, `SHOW VARIABLES` |
| `DESCRIBE` / `DESC` | `DESCRIBE user` |
| `EXPLAIN` | `EXPLAIN SELECT * FROM user` |

### 1.2 禁止的 SQL 类型

| 禁止 | 原因 |
|------|------|
| `INSERT` / `UPDATE` / `DELETE` | DML 修改数据，P0 不允许 |
| `CREATE` / `DROP` / `ALTER` / `TRUNCATE` | DDL 修改结构 |
| `CALL` / `EXECUTE` | 执行存储过程 |
| `USE` | 切换数据库（本项目已显式传递 databaseName） |
| 多语句（含分号分隔） | 防止绕过单语句校验 |

### 1.3 后端校验规则

校验分两层：

**第一层：正则校验（禁止危险关键字）**

```java
// 提取 SQL 中第一个关键字
String trimmed = sql.trim().toUpperCase();
// 只允许以下关键字开头
String[] ALLOWED_PREFIXES = {"SELECT", "SHOW", "DESCRIBE", "DESC", "EXPLAIN"};
```

**第二层：SQL 中不得包含禁止关键字**

```java
// 去除字符串字面量和注释后，检查是否包含危险关键字
String[] FORBIDDEN_KEYWORDS = {
    "INSERT", "UPDATE", "DELETE", "DROP", "ALTER", "CREATE",
    "TRUNCATE", "CALL", "EXEC", "USE", "RENAME", "GRANT", "REVOKE"
};
```

**第三层：防止多语句执行**

```java
// 去除字符串字面量后，检查是否含有多余的分号
// 允许：SELECT ... ;（尾部分号）
// 禁止：SELECT ... ; DROP TABLE ...
```

### 1.4 结果集限制

| 限制项 | 规则 | 原因 |
|--------|------|------|
| 最大返回行数 | 500 行 | 防止大结果集撑爆浏览器内存 |
| 结果集分页 | 默认 100 条/页 | 前端分页加载 |
| 执行超时 | 30 秒 | 防止慢查询阻塞连接池 |
| 单条 SQL 最大长度 | 65535 字符 | 防止超长 SQL |

---

## 二、后端设计与实现

### 2.1 整体架构

```
Controller  ->  Service  ->  MySqlAdapter  ->  JDBC / Mapper  ->  MySQL
```

SQL 执行器复用 `MySqlAdapter` 中的 JDBC 工具方法（`jdbcQuery`），因为：
1. 动态 SQL 无法预写 Mapper XML
2. 需要读取任意 `SELECT` 的结果集元数据（列名、类型）
3. 已有 `ConnectionContext.getDataSource().getConnection()` 模式

### 2.2 新增文件清单

```
后端新增：
  src/main/java/com/example/webmysql/
    ├─ dto/sql/
    │   ├─ SqlExecuteRequest.java       # SQL执行请求DTO
    │   ├─ SqlExecuteResponse.java      # SQL执行响应VO
    │   ├─ SqlResultColumn.java         # 结果集列信息
    │   ├─ SqlResultRow.java            # 结果集行数据
    │   └─ SqlHistoryVO.java            # 查询历史VO
    ├─ mapper/
    │   └─ SqlHistoryMapper.java        # 查询历史Mapper接口
    ├─ service/
    │   ├─ SqlService.java              # SQL服务接口
    │   └─ impl/
    │       └─ SqlServiceImpl.java      # SQL服务实现
    └─ controller/
        └─ SqlController.java           # SQL控制器

  src/main/resources/mapper/
    └─ SqlHistoryMapper.xml             # 查询历史SQL
```

### 2.3 DTO / VO 设计

#### `SqlExecuteRequest.java`

```java
package com.example.webmysql.dto.sql;

public class SqlExecuteRequest {
    // SQL 语句
    private String sql;

    // 可选：指定要查询的数据库（不传则使用当前选中数据库）
    private String databaseName;

    // 可选：分页参数（当前页，从1开始）
    private Integer page;

    // 可选：每页条数（默认100，最大500）
    private Integer pageSize;

    // getters / setters
}
```

**字段说明：**
- `sql`：必填，原始 SQL 语句
- `databaseName`：可选，允许跨库查询时指定目标库
- `page` / `pageSize`：可选，结果集分页

#### `SqlResultColumn.java`

```java
package com.example.webmysql.dto.sql;

public class SqlResultColumn {
    // 列名（别名优先）
    private String name;
    // 列类型（如 VARCHAR, INT, BIGINT）
    private String type;
    // 是否可为空
    private Boolean nullable;

    // getters / setters
}
```

#### `SqlResultRow.java`

```java
package com.example.webmysql.dto.sql;

import java.util.LinkedHashMap;
import java.util.Map;

public class SqlResultRow {
    // 有序Map，保证列顺序与查询结果一致
    private Map<String, Object> values = new LinkedHashMap<>();

    public Map<String, Object> getValues() {
        return values;
    }

    public void setValues(Map<String, Object> values) {
        this.values = values;
    }
}
```

> **注意**：使用 `LinkedHashMap` 保证前端渲染时列顺序与 SQL 查询结果一致。

#### `SqlExecuteResponse.java`

```java
package com.example.webmysql.dto.sql;

import java.util.List;

public class SqlExecuteResponse {
    // 是否成功
    private boolean success;
    // 错误信息（失败时）
    private String error;
    // 影响行数（SHOW/DESCRIBE 等非 SELECT 场景）
    private int affectedRows;
    // 执行耗时（毫秒）
    private long elapsedMs;
    // 列信息
    private List<SqlResultColumn> columns;
    // 行数据
    private List<SqlResultRow> rows;
    // 总行数（用于分页）
    private long totalRows;
    // 当前页
    private int page;
    // 每页条数
    private int pageSize;

    // getters / setters
}
```

#### `SqlHistoryVO.java`

```java
package com.example.webmysql.vo;

import java.time.LocalDateTime;

public class SqlHistoryVO {
    private Long id;
    private String connectionId;
    private String sql;
    private LocalDateTime executedAt;
    private int affectedRows;
    private long elapsedMs;
    private boolean success;
    private String error;

    // getters / setters
}
```

### 2.4 Mapper 设计

#### `SqlHistoryMapper.java`

```java
package com.example.webmysql.mapper;

import com.example.webmysql.vo.SqlHistoryVO;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface SqlHistoryMapper {

    @Insert("INSERT INTO sql_history (connection_id, sql, executed_at, affected_rows, elapsed_ms, success, error) " +
            "VALUES (#{connectionId}, #{sql}, #{executedAt}, #{affectedRows}, #{elapsedMs}, #{success}, #{error})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    void insert(SqlHistoryVO history);

    @Select("SELECT id, connection_id AS connectionId, sql, executed_at AS executedAt, " +
            "affected_rows AS affectedRows, elapsed_ms AS elapsedMs, success, error " +
            "FROM sql_history " +
            "WHERE connection_id = #{connectionId} " +
            "ORDER BY executed_at DESC " +
            "LIMIT 100")
    List<SqlHistoryVO> findByConnectionId(@Param("connectionId") String connectionId);

    @Select("SELECT COUNT(1) FROM sql_history WHERE connection_id = #{connectionId}")
    long countByConnectionId(@Param("connectionId") String connectionId);

    @Delete("DELETE FROM sql_history WHERE connection_id = #{connectionId}")
    void deleteByConnectionId(@Param("connectionId") String connectionId);
}
```

> **注意**：`sql_history` 表需要在首次启动时自动创建。需要在 `DataSourceInitializer` 或应用启动时执行建表 SQL。

#### 自动建表 SQL

在 `src/main/resources/schema.sql` 中（新建文件）：

```sql
CREATE TABLE IF NOT EXISTS sql_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    connection_id VARCHAR(64) NOT NULL,
    sql TEXT NOT NULL,
    executed_at DATETIME NOT NULL,
    affected_rows INT DEFAULT 0,
    elapsed_ms BIGINT DEFAULT 0,
    success TINYINT(1) DEFAULT 1,
    error TEXT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE INDEX idx_connection_executed ON sql_history (connection_id, executed_at DESC);
```

### 2.5 SQL 校验器

新建 `SqlValidator.java`：

```java
package com.example.webmysql.security;

import com.example.webmysql.common.BizException;

public class SqlValidator {

    // 允许的语句类型
    private static final String[] ALLOWED_PREFIXES = {
        "SELECT", "SHOW", "DESCRIBE", "DESC", "EXPLAIN"
    };

    // 禁止的关键字（在去除字符串和注释后检查）
    private static final String[] FORBIDDEN_KEYWORDS = {
        "INSERT", "UPDATE", "DELETE", "DROP", "ALTER", "CREATE",
        "TRUNCATE", "CALL", "EXEC", "USE", "RENAME", "GRANT", "REVOKE",
        "REPLACE", "INTO", "FROM", "VALUES"  // 注意：FROM/VALUES 在 SELECT 中是允许的
        // 上面的 FROM/VALUES 不放在禁止列表里，因为 SELECT 需要它们
        // 改为更精准的判断：禁止的 DML/DDL 关键字
    };

    // 修正后：只禁止真正危险的关键字
    private static final String[] DML_DDL_KEYWORDS = {
        "INSERT", "UPDATE", "DELETE", "DROP", "ALTER", "CREATE",
        "TRUNCATE", "CALL", "EXEC", "USE", "RENAME", "GRANT", "REVOKE",
        "REPLACE"
    };

    // 最大 SQL 长度
    private static final int MAX_SQL_LENGTH = 65535;
    // 结果集最大行数
    private static final int MAX_RESULT_ROWS = 500;

    public static void validate(String sql) {
        if (sql == null || sql.isBlank()) {
            throw new BizException("SQL 语句不能为空");
        }

        String trimmed = sql.trim();

        if (trimmed.length() > MAX_SQL_LENGTH) {
            throw new BizException("SQL 语句过长，最大支持 " + MAX_SQL_LENGTH + " 字符");
        }

        // 提取第一条语句（处理多语句的情况）
        String firstStatement = extractFirstStatement(trimmed);

        // 检查是否以允许的关键字开头
        String upper = firstStatement.toUpperCase();
        boolean allowed = false;
        for (String prefix : ALLOWED_PREFIXES) {
            if (upper.startsWith(prefix + " ") || upper.startsWith(prefix + "(") || upper.equals(prefix)) {
                allowed = true;
                break;
            }
        }
        if (!allowed) {
            throw new BizException("不允许执行此类型的 SQL 语句，仅允许 SELECT、SHOW、DESCRIBE、EXPLAIN");
        }

        // 检查是否包含 DML/DDL 关键字（防止绕过）
        String stripped = stripCommentsAndStrings(firstStatement);
        for (String keyword : DML_DDL_KEYWORDS) {
            // 使用词边界匹配，避免误伤 SELECT 中的子查询
            if (containsKeyword(stripped, keyword)) {
                throw new BizException("SQL 中包含不允许的关键字：" + keyword);
            }
        }

        // 检查是否含有多条语句（允许末尾分号，但不允许中间分号）
        int semicolonCount = countSemicolonsOutsideStrings(trimmed);
        if (semicolonCount > 1 || (semicolonCount == 1 && !trimmed.trim().endsWith(";"))) {
            throw new BizException("不支持执行多条 SQL 语句");
        }
    }

    public static int getMaxResultRows() {
        return MAX_RESULT_ROWS;
    }

    // 提取第一条 SQL 语句
    private static String extractFirstStatement(String sql) {
        StringBuilder result = new StringBuilder();
        boolean inString = false;
        char stringChar = 0;

        for (int i = 0; i < sql.length(); i++) {
            char c = sql.charAt(i);

            if (!inString && (c == '\'' || c == '"' || c == '`')) {
                inString = true;
                stringChar = c;
                result.append(c);
            } else if (inString && c == stringChar) {
                inString = false;
                result.append(c);
            } else if (!inString && c == ';') {
                break;  // 遇到第一个分号就停止
            } else if (!inString && c == '-' && i + 1 < sql.length() && sql.charAt(i + 1) == '-') {
                // 跳过行注释
                while (i < sql.length() && sql.charAt(i) != '\n') i++;
                continue;
            } else if (!inString && c == '/' && i + 1 < sql.length() && sql.charAt(i + 1) == '*') {
                // 跳过块注释
                i += 2;
                while (i < sql.length() - 1 && !(sql.charAt(i) == '*' && sql.charAt(i + 1) == '/')) i++;
                i++; // 跳过 */
                continue;
            } else {
                result.append(c);
            }
        }

        return result.toString().trim();
    }

    // 去除字符串字面量和注释
    private static String stripCommentsAndStrings(String sql) {
        StringBuilder result = new StringBuilder();
        boolean inString = false;
        char stringChar = 0;

        for (int i = 0; i < sql.length(); i++) {
            char c = sql.charAt(i);

            if (!inString && (c == '\'' || c == '"' || c == '`')) {
                inString = true;
                stringChar = c;
            } else if (inString && c == stringChar) {
                inString = false;
            } else if (!inString && c == '-' && i + 1 < sql.length() && sql.charAt(i + 1) == '-') {
                while (i < sql.length() && sql.charAt(i) != '\n') i++;
                continue;
            } else if (!inString && c == '/' && i + 1 < sql.length() && sql.charAt(i + 1) == '*') {
                i += 2;
                while (i < sql.length() - 1 && !(sql.charAt(i) == '*' && sql.charAt(i + 1) == '/')) i++;
                i++;
                continue;
            } else {
                result.append(c);
            }
        }

        return result.toString();
    }

    // 检查是否包含关键字（词边界匹配）
    private static boolean containsKeyword(String text, String keyword) {
        String upper = text.toUpperCase();
        String upperKeyword = keyword.toUpperCase();
        int index = 0;
        while ((index = upper.indexOf(upperKeyword, index)) != -1) {
            // 检查前一个字符（必须是边界字符）
            boolean beforeOk = index == 0 || !Character.isLetterOrDigit(upper.charAt(index - 1));
            // 检查后一个字符
            int afterIndex = index + upperKeyword.length();
            boolean afterOk = afterIndex >= upper.length() || !Character.isLetterOrDigit(upper.charAt(afterIndex));
            if (beforeOk && afterOk) {
                return true;
            }
            index += upperKeyword.length();
        }
        return false;
    }

    // 统计字符串外部的分号数量
    private static int countSemicolonsOutsideStrings(String sql) {
        int count = 0;
        boolean inString = false;
        char stringChar = 0;

        for (int i = 0; i < sql.length(); i++) {
            char c = sql.charAt(i);
            if (!inString && (c == '\'' || c == '"' || c == '`')) {
                inString = true;
                stringChar = c;
            } else if (inString && c == stringChar) {
                inString = false;
            } else if (!inString && c == ';') {
                count++;
            }
        }
        return count;
    }
}
```

### 2.6 Service 设计

#### `SqlService.java`

```java
package com.example.webmysql.service;

import com.example.webmysql.dto.sql.SqlExecuteRequest;
import com.example.webmysql.dto.sql.SqlExecuteResponse;
import com.example.webmysql.vo.SqlHistoryVO;

import java.util.List;

public interface SqlService {
    // 执行 SQL
    SqlExecuteResponse execute(String connectionId, SqlExecuteRequest request);

    // 查询历史
    List<SqlHistoryVO> history(String connectionId);

    // 清除历史
    void clearHistory(String connectionId);
}
```

#### `SqlServiceImpl.java`

```java
package com.example.webmysql.service.impl;

import com.example.webmysql.common.BizException;
import com.example.webmysql.common.PageResult;
import com.example.webmysql.db.ConnectionContext;
import com.example.webmysql.db.ConnectionRegistry;
import com.example.webmysql.db.adapter.DbAdapter;
import com.example.webmysql.dto.data.RowCreateRequest;
import com.example.webmysql.dto.sql.SqlExecuteRequest;
import com.example.webmysql.dto.sql.SqlExecuteResponse;
import com.example.webmysql.dto.sql.SqlResultColumn;
import com.example.webmysql.dto.sql.SqlResultRow;
import com.example.webmysql.mapper.SqlHistoryMapper;
import com.example.webmysql.security.SqlIdentifierValidator;
import com.example.webmysql.security.SqlValidator;
import com.example.webmysql.service.SqlService;
import com.example.webmysql.vo.SqlHistoryVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class SqlServiceImpl implements SqlService {

    private static final int DEFAULT_PAGE_SIZE = 100;
    private static final int MAX_PAGE_SIZE = 500;
    private static final int EXECUTION_TIMEOUT_SECONDS = 30;

    private final ConnectionRegistry registry;
    private final SqlHistoryMapper historyMapper;

    public SqlServiceImpl(ConnectionRegistry registry, SqlHistoryMapper historyMapper) {
        this.registry = registry;
        this.historyMapper = historyMapper;
    }

    @Override
    public SqlExecuteResponse execute(String connectionId, SqlExecuteRequest request) {
        ConnectionContext context = registry.require(connectionId);
        String sql = request.getSql();
        if (sql == null || sql.isBlank()) {
            throw new BizException("SQL 语句不能为空");
        }

        // 校验 SQL 类型
        SqlValidator.validate(sql);

        // 确定目标数据库
        String databaseName = request.getDatabaseName();
        if (databaseName != null && !databaseName.isBlank()) {
            SqlIdentifierValidator.validate(databaseName, "数据库名");
        }

        // 分页参数
        int page = request.getPage() != null && request.getPage() > 0 ? request.getPage() : 1;
        int pageSize = request.getPageSize() != null
                ? Math.min(Math.max(request.getPageSize(), 1), MAX_PAGE_SIZE)
                : DEFAULT_PAGE_SIZE;

        long startTime = System.currentTimeMillis();
        SqlExecuteResponse response = new SqlExecuteResponse();
        response.setSuccess(false);
        response.setPage(page);
        response.setPageSize(pageSize);

        DataSource dataSource = context.getDataSource();
        // 使用独立的 Connection 以避免影响连接池
        try (Connection conn = dataSource.getConnection()) {
            conn.setNetworkTimeout(
                    java.util.concurrent.Executors.newSingleThreadExecutor(),
                    EXECUTION_TIMEOUT_SECONDS * 1000
            );

            // 如果指定了数据库，先执行 USE
            if (databaseName != null && !databaseName.isBlank()) {
                try (Statement stmt = conn.createStatement()) {
                    stmt.execute("USE " + context.getAdapter().dialect().quoteIdentifier(databaseName));
                }
            }

            String upperSql = sql.trim().toUpperCase();

            // 非 SELECT 语句返回影响行数
            if (!upperSql.startsWith("SELECT") && !upperSql.startsWith("SHOW")
                    && !upperSql.startsWith("DESCRIBE") && !upperSql.startsWith("DESC")
                    && !upperSql.startsWith("EXPLAIN")) {
                // 理论上不会走到这里，因为前面已经校验过了
                throw new BizException("仅允许执行查询类 SQL");
            }

            if (upperSql.startsWith("SELECT")) {
                executeSelect(conn, sql, pageSize, response);
            } else {
                executeShowOrDescribe(conn, sql, response);
            }

            response.setSuccess(true);
            response.setElapsedMs(System.currentTimeMillis() - startTime);

        } catch (BizException e) {
            response.setError(e.getMessage());
            response.setElapsedMs(System.currentTimeMillis() - startTime);
            return response;
        } catch (SQLException e) {
            response.setError("SQL 执行失败：" + e.getMessage());
            response.setElapsedMs(System.currentTimeMillis() - startTime);
            return response;
        } catch (Exception e) {
            response.setError("执行出错：" + e.getMessage());
            response.setElapsedMs(System.currentTimeMillis() - startTime);
            return response;
        } finally {
            // 异步保存历史（不阻塞响应）
            saveHistoryAsync(connectionId, sql, response);
        }

        return response;
    }

    private void executeSelect(Connection conn, String sql, int pageSize,
                               SqlExecuteResponse response) throws SQLException {
        // 先查询总行数（通过 COUNT(*) 子查询）
        String countSql = buildCountSql(sql);
        long totalRows;
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(countSql)) {
            rs.next();
            totalRows = rs.getLong(1);
        }

        // 构建分页 SQL
        String pagedSql = buildPagedSql(sql, 1, SqlValidator.getMaxResultRows());

        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(pagedSql)) {

            ResultSetMetaData metaData = rs.getMetaData();
            int columnCount = metaData.getColumnCount();

            // 解析列信息
            List<SqlResultColumn> columns = new ArrayList<>(columnCount);
            for (int i = 1; i <= columnCount; i++) {
                SqlResultColumn col = new SqlResultColumn();
                col.setName(metaData.getColumnLabel(i));
                col.setType(metaData.getColumnTypeName(i));
                col.setNullable(metaData.isNullable(i) == ResultSetMetaData.columnNullable);
                columns.add(col);
            }
            response.setColumns(columns);

            // 读取行数据（限制最大行数）
            List<SqlResultRow> rows = new ArrayList<>();
            int maxRows = (int) Math.min(totalRows, SqlValidator.getMaxResultRows());
            for (int i = 0; i < maxRows && rs.next(); i++) {
                SqlResultRow row = new SqlResultRow();
                Map<String, Object> values = new LinkedHashMap<>(columnCount);
                for (int j = 1; j <= columnCount; j++) {
                    values.put(metaData.getColumnLabel(j), rs.getObject(j));
                }
                row.setValues(values);
                rows.add(row);
            }
            response.setRows(rows);
            response.setTotalRows(totalRows);
            response.setAffectedRows(totalRows);

            // 如果结果被截断，在错误信息中提示
            if (totalRows > SqlValidator.getMaxResultRows()) {
                response.setError("结果集过大，仅展示前 " + SqlValidator.getMaxResultRows() + " 行");
            }
        }
    }

    private void executeShowOrDescribe(Connection conn, String sql,
                                       SqlExecuteResponse response) throws SQLException {
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            ResultSetMetaData metaData = rs.getMetaData();
            int columnCount = metaData.getColumnCount();

            // 解析列信息
            List<SqlResultColumn> columns = new ArrayList<>(columnCount);
            for (int i = 1; i <= columnCount; i++) {
                SqlResultColumn col = new SqlResultColumn();
                col.setName(metaData.getColumnLabel(i));
                col.setType(metaData.getColumnTypeName(i));
                col.setNullable(metaData.isNullable(i) == ResultSetMetaData.columnNullable);
                columns.add(col);
            }
            response.setColumns(columns);

            // 读取行数据
            List<SqlResultRow> rows = new ArrayList<>();
            int count = 0;
            int maxRows = SqlValidator.getMaxResultRows();
            while (rs.next() && count < maxRows) {
                SqlResultRow row = new SqlResultRow();
                Map<String, Object> values = new LinkedHashMap<>(columnCount);
                for (int j = 1; j <= columnCount; j++) {
                    values.put(metaData.getColumnLabel(j), rs.getObject(j));
                }
                row.setValues(values);
                rows.add(row);
                count++;
            }
            response.setRows(rows);
            response.setTotalRows(count);
            response.setAffectedRows(count);

            // 如果结果被截断
            if (count >= maxRows) {
                response.setError("结果集过大，仅展示前 " + maxRows + " 行");
            }
        }
    }

    // 构建 COUNT(*) 子查询
    private String buildCountSql(String originalSql) {
        String trimmed = originalSql.trim();
        // 去除尾部分号
        if (trimmed.endsWith(";")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1).trim();
        }

        // 检查是否包含 GROUP BY
        String upper = trimmed.toUpperCase();
        if (upper.contains(" GROUP BY ")) {
            // 有 GROUP BY 时用近似统计
            return "SELECT COUNT(1) FROM (" + trimmed + ") AS __count_tbl";
        }

        // 无 GROUP BY：尝试只替换 SELECT 后的内容
        if (upper.startsWith("SELECT ")) {
            // 查找 FROM 的位置
            int fromIndex = upper.indexOf(" FROM ");
            if (fromIndex > 0) {
                String fromClause = trimmed.substring(fromIndex);
                return "SELECT COUNT(1) " + fromClause;
            }
        }

        // 兜底
        return "SELECT COUNT(1) FROM (" + trimmed + ") AS __count_tbl";
    }

    // 构建分页 SQL（MySQL LIMIT）
    private String buildPagedSql(String originalSql, int page, int pageSize) {
        String trimmed = originalSql.trim();
        if (trimmed.endsWith(";")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1).trim();
        }

        // 如果 SQL 中已包含 LIMIT，则替换
        String upper = trimmed.toUpperCase();
        if (upper.contains(" LIMIT ")) {
            // 正则替换最后一个 LIMIT 子句
            trimmed = trimmed.replaceAll("(?i)\\s+LIMIT\\s+\\d+(\\s+OFFSET\\s+\\d+)?\\s*$", "");
        }

        int offset = (page - 1) * pageSize;
        return trimmed + " LIMIT " + pageSize + " OFFSET " + offset;
    }

    // 异步保存查询历史
    private void saveHistoryAsync(String connectionId, String sql, SqlExecuteResponse response) {
        try {
            SqlHistoryVO history = new SqlHistoryVO();
            history.setConnectionId(connectionId);
            history.setSql(sql);
            history.setExecutedAt(LocalDateTime.now());
            history.setAffectedRows((int) response.getAffectedRows());
            history.setElapsedMs(response.getElapsedMs());
            history.setSuccess(response.isSuccess());
            history.setError(response.getError());
            historyMapper.insert(history);
        } catch (Exception e) {
            // 历史记录保存失败不影响主流程
        }
    }

    @Override
    public List<SqlHistoryVO> history(String connectionId) {
        return historyMapper.findByConnectionId(connectionId);
    }

    @Override
    public void clearHistory(String connectionId) {
        historyMapper.deleteByConnectionId(connectionId);
    }
}
```

### 2.7 Controller 设计

```java
package com.example.webmysql.controller;

import com.example.webmysql.common.ApiResponse;
import com.example.webmysql.dto.sql.SqlExecuteRequest;
import com.example.webmysql.dto.sql.SqlExecuteResponse;
import com.example.webmysql.service.SqlService;
import com.example.webmysql.vo.SqlHistoryVO;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/connections/{connectionId}/sql")
public class SqlController {

    private final SqlService sqlService;

    public SqlController(SqlService sqlService) {
        this.sqlService = sqlService;
    }

    /**
     * 执行 SQL 查询
     * POST /api/connections/{connectionId}/sql/execute
     */
    @PostMapping("/execute")
    public ApiResponse<SqlExecuteResponse> execute(
            @PathVariable String connectionId,
            @RequestBody SqlExecuteRequest request) {
        return ApiResponse.ok("查询完成", sqlService.execute(connectionId, request));
    }

    /**
     * 查询历史记录
     * GET /api/connections/{connectionId}/sql/history
     */
    @GetMapping("/history")
    public ApiResponse<List<SqlHistoryVO>> history(@PathVariable String connectionId) {
        return ApiResponse.ok(sqlService.history(connectionId));
    }

    /**
     * 清除历史记录
     * DELETE /api/connections/{connectionId}/sql/history
     */
    @DeleteMapping("/history")
    public ApiResponse<Void> clearHistory(@PathVariable String connectionId) {
        sqlService.clearHistory(connectionId);
        return ApiResponse.ok("历史记录已清除");
    }
}
```

---

## 三、前端设计与实现

### 3.1 依赖安装

需要集成 Monaco Editor（VS Code 同款编辑器内核）：

```bash
cd frontend
npm install monaco-editor @monaco-editor/loader
```

### 3.2 新增文件清单

```
前端新增：
  frontend/src/
    ├─ api/
    │   └─ sql.ts                      # SQL 相关 API
    ├─ components/
    │   └─ sql/
    │       ├─ SqlEditor.vue           # SQL 编辑器组件（Monaco Editor）
    │       ├─ SqlResultPanel.vue      # 查询结果面板
    │       └─ SqlHistoryPanel.vue     # 查询历史侧边栏
    ├─ types/
    │   └─ sql.ts                      # SQL 相关 TypeScript 类型
    └─ views/
        └─ SqlView.vue                 # SQL 编辑器页面
```

### 3.3 API 层

#### `sql.ts`

```typescript
import { request, unwrap } from './request';

// ─── 类型定义 ────────────────────────────────

export interface SqlExecuteRequest {
  sql: string;
  databaseName?: string;
  page?: number;
  pageSize?: number;
}

export interface SqlResultColumn {
  name: string;
  type: string;
  nullable: boolean;
}

export interface SqlResultRow {
  values: Record<string, unknown>;
}

export interface SqlExecuteResponse {
  success: boolean;
  error: string;
  affectedRows: number;
  elapsedMs: number;
  columns: SqlResultColumn[];
  rows: SqlResultRow[];
  totalRows: number;
  page: number;
  pageSize: number;
}

export interface SqlHistoryVO {
  id: number;
  connectionId: string;
  sql: string;
  executedAt: string;
  affectedRows: number;
  elapsedMs: number;
  success: boolean;
  error: string;
}

// ─── API 方法 ────────────────────────────────

export function executeSql(connectionId: string, data: SqlExecuteRequest) {
  return unwrap<SqlExecuteResponse>(request.post(`/connections/${connectionId}/sql/execute`, data));
}

export function getSqlHistory(connectionId: string) {
  return unwrap<SqlHistoryVO[]>(request.get(`/connections/${connectionId}/sql/history`));
}

export function clearSqlHistory(connectionId: string) {
  return unwrap<void>(request.delete(`/connections/${connectionId}/sql/history`));
}
```

### 3.4 类型定义

#### `types/sql.ts`

```typescript
export interface SqlExecuteRequest {
  sql: string;
  databaseName?: string;
  page?: number;
  pageSize?: number;
}

export interface SqlResultColumn {
  name: string;
  type: string;
  nullable: boolean;
}

export interface SqlResultRow {
  values: Record<string, unknown>;
}

export interface SqlExecuteResponse {
  success: boolean;
  error: string;
  affectedRows: number;
  elapsedMs: number;
  columns: SqlResultColumn[];
  rows: SqlResultRow[];
  totalRows: number;
  page: number;
  pageSize: number;
}

export interface SqlHistoryVO {
  id: number;
  connectionId: string;
  sql: string;
  executedAt: string;
  affectedRows: number;
  elapsedMs: number;
  success: boolean;
  error: string;
}
```

### 3.5 路由配置

在 `frontend/src/router/index.ts` 中新增 SQL 编辑器路由：

```typescript
import SqlView from '../views/SqlView.vue';

const routes = [
  // ... 现有路由
  {
    path: '/sql',
    name: 'SqlEditor',
    component: SqlView,
    meta: { requiresConnection: true }
  }
];
```

### 3.6 组件设计

#### `SqlEditor.vue` — Monaco Editor 封装

```vue
<script setup lang="ts">
import { onMounted, ref, watch } from 'vue';
import * as monaco from 'monaco-editor';

const props = defineProps<{
  modelValue: string;
  connectionId: string;
}>();

const emit = defineEmits<{
  'update:modelValue': [value: string];
  'execute': [sql: string];
}>();

const editorContainer = ref<HTMLDivElement | null>(null);
let editor: monaco.editor.IStandaloneCodeEditor | null = null;

onMounted(() => {
  if (!editorContainer.value) return;

  editor = monaco.editor.create(editorContainer.value, {
    value: props.modelValue,
    language: 'sql',
    theme: 'vs',
    fontSize: 14,
    fontFamily: "'JetBrains Mono', 'Fira Code', 'Consolas', monospace",
    lineNumbers: 'on',
    minimap: { enabled: false },
    scrollBeyondLastLine: false,
    automaticLayout: true,
    padding: { top: 12 },
    roundedSelection: true,
    cursorBlinking: 'smooth',
    cursorSmoothCaretAnimation: 'on',
    smoothScrolling: true,
    tabSize: 2,
    wordWrap: 'on',
    folding: true,
    renderLineHighlight: 'all',
    suggest: {
      showKeywords: true,
      showTables: true,        // 后续可通过后端提供表名自动补全
      showColumns: true,       // 后续可通过后端提供字段名自动补全
      showFunctions: true,
    },
  });

  editor.onDidChangeModelContent(() => {
    emit('update:modelValue', editor!.getValue());
  });

  // Ctrl+Enter 执行
  editor.addCommand(monaco.KeyMod.CtrlCmd | monaco.KeyCode.Enter, () => {
    const sql = editor!.getValue().trim();
    if (sql) {
      emit('execute', sql);
    }
  });
});

watch(() => props.modelValue, (newVal) => {
  if (editor && newVal !== editor.getValue()) {
    editor.setValue(newVal);
  }
});
</script>

<template>
  <div ref="editorContainer" class="sql-editor-container"></div>
</template>

<style scoped>
.sql-editor-container {
  width: 100%;
  height: 100%;
  min-height: 200px;
  border: 1px solid #e2e8f0;
  border-radius: 6px;
  overflow: hidden;
}
</style>
```

#### `SqlResultPanel.vue` — 查询结果展示

```vue
<script setup lang="ts">
import type { SqlExecuteResponse, SqlResultColumn, SqlResultRow } from '../types/sql';

const props = defineProps<{
  result: SqlExecuteResponse | null;
  loading: boolean;
}>();

function displayValue(value: unknown): string {
  if (value == null) return 'NULL';
  if (typeof value === 'object') return JSON.stringify(value);
  return String(value);
}
</script>

<template>
  <div class="sql-result-panel">
    <!-- 状态栏 -->
    <div v-if="result" class="result-status-bar">
      <div class="status-left">
        <span v-if="result.success" class="ui-badge ui-badge-success">
          ✓ 查询成功
        </span>
        <span v-else class="ui-badge ui-badge-danger">
          ✗ 查询失败
        </span>
        <span class="text-sm text-slate-500">
          影响 {{ result.affectedRows }} 行 · 耗时 {{ result.elapsedMs }}ms
        </span>
      </div>
      <div v-if="result.error" class="text-sm text-red-600">
        {{ result.error }}
      </div>
    </div>

    <!-- 加载状态 -->
    <div v-if="loading" class="p-8 text-center text-slate-500">
      执行中...
    </div>

    <!-- 空状态 -->
    <div v-else-if="!result || !result.columns?.length" class="p-8 text-center text-slate-400">
      执行 SQL 后此处展示结果
    </div>

    <!-- 结果表格 -->
    <div v-else-if="result.rows?.length" class="result-table-wrap">
      <table class="ui-table">
        <thead>
          <tr>
            <th v-for="col in result.columns" :key="col.name">
              {{ col.name }}
              <span class="text-xs text-slate-400">{{ col.type }}</span>
            </th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="(row, idx) in result.rows" :key="idx">
            <td v-for="col in result.columns" :key="col.name" class="truncate-cell">
              {{ displayValue(row.values[col.name]) }}
            </td>
          </tr>
        </tbody>
      </table>
    </div>

    <!-- 无结果 -->
    <div v-else-if="result.columns?.length" class="p-6 text-center text-slate-400">
      查询返回 0 行
    </div>
  </div>
</template>

<style scoped>
.sql-result-panel {
  border-top: 1px solid #e2e8f0;
  background: #fff;
}

.result-status-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 8px 16px;
  border-bottom: 1px solid #f1f5f9;
  background: #f8fafc;
}

.result-table-wrap {
  overflow-x: auto;
  max-height: 400px;
  overflow-y: auto;
}
</style>
```

#### `SqlHistoryPanel.vue` — 查询历史

```vue
<script setup lang="ts">
import { onMounted, ref } from 'vue';
import {
  Clock,
  Play,
  Trash2,
  X
} from 'lucide-vue-next';
import type { SqlHistoryVO } from '../types/sql';
import { getSqlHistory, clearSqlHistory } from '../api/sql';

const props = defineProps<{
  connectionId: string;
}>();

const emit = defineEmits<{
  'loadSql': [sql: string];
  'close': [];
}>();

const history = ref<SqlHistoryVO[]>([]);
const loading = ref(false);

async function load() {
  loading.value = true;
  try {
    history.value = await getSqlHistory(props.connectionId);
  } finally {
    loading.value = false;
  }
}

async function clearAll() {
  await clearSqlHistory(props.connectionId);
  history.value = [];
}

function useSql(item: SqlHistoryVO) {
  emit('loadSql', item.sql);
}

function formatTime(iso: string): string {
  const date = new Date(iso);
  const now = new Date();
  const diff = now.getTime() - date.getTime();
  if (diff < 60000) return '刚刚';
  if (diff < 3600000) return Math.floor(diff / 60000) + ' 分钟前';
  if (diff < 86400000) return Math.floor(diff / 3600000) + ' 小时前';
  return date.toLocaleDateString('zh-CN') + ' ' + date.toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' });
}

onMounted(load);
</script>

<template>
  <div class="sql-history-panel">
    <div class="panel-header">
      <h3 class="panel-title">
        <Clock :size="16" />
        查询历史
      </h3>
      <div class="panel-actions">
        <button class="ui-button ui-button-ghost" type="button" @click="clearAll" :disabled="!history.length">
          <Trash2 :size="14" />
        </button>
        <button class="ui-button ui-button-ghost" type="button" @click="emit('close')">
          <X :size="14" />
        </button>
      </div>
    </div>

    <div v-if="loading" class="p-4 text-center text-sm text-slate-400">
      加载中...
    </div>

    <div v-else-if="!history.length" class="p-4 text-center text-sm text-slate-400">
      暂无查询历史
    </div>

    <div v-else class="history-list">
      <button
        v-for="item in history"
        :key="item.id"
        type="button"
        class="history-item"
        @click="useSql(item)"
      >
        <div class="history-sql">{{ item.sql }}</div>
        <div class="history-meta">
          <span :class="item.success ? 'text-emerald-600' : 'text-red-600'">
            {{ item.success ? '✓' : '✗' }}
          </span>
          <span class="text-slate-400">{{ item.elapsedMs }}ms</span>
          <span class="text-slate-400">{{ formatTime(item.executedAt) }}</span>
        </div>
      </button>
    </div>
  </div>
</template>

<style scoped>
.sql-history-panel {
  display: flex;
  flex-direction: column;
  height: 100%;
  border-left: 1px solid #e2e8f0;
  background: #fff;
}

.panel-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 12px;
  border-bottom: 1px solid #e2e8f0;
}

.panel-title {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  font-weight: 600;
  color: #334155;
}

.panel-actions {
  display: flex;
  gap: 2px;
}

.history-list {
  flex: 1;
  overflow-y: auto;
}

.history-item {
  display: block;
  width: 100%;
  padding: 8px 12px;
  text-align: left;
  border-bottom: 1px solid #f1f5f9;
  cursor: pointer;
  transition: background 0.15s;
}

.history-item:hover {
  background: #f8fafc;
}

.history-sql {
  font-family: 'JetBrains Mono', 'Fira Code', 'Consolas', monospace;
  font-size: 12px;
  color: #334155;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.history-meta {
  display: flex;
  gap: 8px;
  margin-top: 4px;
  font-size: 11px;
}
</style>
```

### 3.7 主页面

#### `SqlView.vue`

```vue
<script setup lang="ts">
import { onMounted, ref } from 'vue';
import {
  ChevronRight,
  CirclePlay,
  Clock,
  Database,
  History,
  PanelRightClose,
  PanelRightOpen,
  Play,
  RotateCcw,
  Trash2
} from 'lucide-vue-next';
import SqlEditor from '../components/sql/SqlEditor.vue';
import SqlResultPanel from '../components/sql/SqlResultPanel.vue';
import SqlHistoryPanel from '../components/sql/SqlHistoryPanel.vue';
import { executeSql, type SqlExecuteResponse, type SqlExecuteRequest } from '../api/sql';
import { connectionStore } from '../stores/connectionStore';
import { schemaStore } from '../stores/schemaStore';
import type { SqlHistoryVO } from '../types/sql';

const sqlInput = ref('');
const result = ref<SqlExecuteResponse | null>(null);
const executing = ref(false);
const showHistory = ref(true);

const connection = connectionStore.connection;
const currentDatabase = schemaStore.currentDatabase;

async function execute() {
  if (!connection.value) return;
  executing.value = true;
  try {
    const request: SqlExecuteRequest = {
      sql: sqlInput.value,
      databaseName: currentDatabase.value || undefined,
    };
    result.value = await executeSql(connection.value.connectionId, request);
  } finally {
    executing.value = false;
  }
}

function loadFromHistory(sql: string) {
  sqlInput.value = sql;
}

function formatSql() {
  // TODO: 后续集成 SQL formatter
  // 当前版本暂不实现
}

function clearResult() {
  result.value = null;
}

onMounted(() => {
  // 如果有选中的数据库，预填充
  if (currentDatabase.value) {
    sqlInput.value = 'SELECT * FROM `' + currentDatabase.value + '`.`table_name` LIMIT 20;';
  }
});
</script>

<template>
  <main class="sql-view">
    <header class="sql-header">
      <div class="header-left">
        <h1 class="text-lg font-semibold text-slate-950">SQL 编辑器</h1>
        <span class="text-sm text-slate-500">
          {{ connection?.host }}:{{ connection?.port }}/{{ currentDatabase || '未选库' }}
        </span>
      </div>
      <div class="header-actions">
        <button class="ui-button ui-button-secondary" type="button" @click="showHistory = !showHistory">
          <PanelRightOpen v-if="!showHistory" :size="16" />
          <PanelRightClose v-else :size="16" />
          历史
        </button>
        <button class="ui-button ui-button-secondary" type="button" @click="formatSql" :disabled="!sqlInput">
          <RotateCcw :size="16" />
          格式化
        </button>
        <button class="ui-button ui-button-primary" type="button" @click="execute" :disabled="executing || !sqlInput.trim()">
          <Play :size="16" />
          {{ executing ? '执行中...' : '执行 (Ctrl+Enter)' }}
        </button>
      </div>
    </header>

    <div class="sql-body">
      <!-- 编辑器区域 -->
      <section class="editor-section">
        <div class="editor-wrap">
          <SqlEditor
            v-model="sqlInput"
            :connection-id="connection?.connectionId || ''"
            @execute="(sql) => { sqlInput = sql; execute(); }"
          />
        </div>

        <!-- 结果面板 -->
        <SqlResultPanel :result="result" :loading="executing" />
      </section>

      <!-- 历史侧边栏 -->
      <aside v-if="showHistory" class="history-aside">
        <SqlHistoryPanel
          :connection-id="connection?.connectionId || ''"
          @load-sql="loadFromHistory"
          @close="showHistory = false"
        />
      </aside>
    </div>
  </main>
</template>

<style scoped>
.sql-view {
  display: flex;
  flex-direction: column;
  height: calc(100dvh - 48px);
  background: #f8fafc;
}

.sql-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 20px;
  border-bottom: 1px solid #e2e8f0;
  background: #fff;
  flex-shrink: 0;
}

.header-left {
  display: flex;
  align-items: baseline;
  gap: 12px;
}

.header-actions {
  display: flex;
  gap: 8px;
}

.sql-body {
  display: flex;
  flex: 1;
  min-height: 0;
}

.editor-section {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.editor-wrap {
  flex: 1;
  min-height: 200px;
  padding: 12px;
}

.history-aside {
  width: 300px;
  flex-shrink: 0;
  overflow: hidden;
}

@media (max-width: 768px) {
  .history-aside {
    position: fixed;
    right: 0;
    top: 0;
    bottom: 0;
    z-index: 30;
    width: 300px;
    box-shadow: -4px 0 12px rgba(0, 0, 0, 0.1);
  }
}
</style>
```

### 3.8 导航入口

在 `WorkspaceView.vue` 的工具栏或侧边栏添加 SQL 编辑器入口按钮：

```vue
<!-- 在 WorkspaceView 的顶部工具栏添加 -->
<button class="ui-button ui-button-primary" type="button" @click="$router.push('/sql')">
  <Code />
  SQL 查询
</button>
```

### 3.9  Monaco Editor 配置

Monaco Editor 需要按需加载语言包。在 `main.ts` 或组件中配置：

```typescript
// 确保 SQL 语言被注册（monaco-editor 默认包含 sql）
import * as monaco from 'monaco-editor';

// 自定义 SQL 补全（P1 增强，P0 可跳过）
monaco.languages.registerCompletionItemProvider('sql', {
  provideCompletionItems: () => {
    // 后续可通过后端接口获取当前数据库的表名和字段名
    // 当前版本返回空，使用基础关键字提示
    return { suggestions: [] };
  }
});
```

---

## 四、集成到现有系统

### 4.1 后端集成点

| 位置 | 操作 |
|------|------|
| `SqlController.java` | 新建 Controller，路径前缀 `/api/connections/{connectionId}/sql` |
| `SqlService.java` + `SqlServiceImpl.java` | 新建 Service，注入 `ConnectionRegistry` 和 `SqlHistoryMapper` |
| `SqlHistoryMapper.java` + `SqlHistoryMapper.xml` | 新建 Mapper，操作 `sql_history` 表 |
| `SqlValidator.java` | 新建安全校验器，放在 `security` 包下 |
| `schema.sql` | 新建文件，包含 `sql_history` 表建表语句 |
| `application.properties` | 配置 `spring.sql.init.mode=always` 启用 `schema.sql` |
| `DbAdapter.java` | **不需要修改**，SQL 执行器直接使用 JDBC |
| `MySqlAdapter.java` | **不需要修改**，复用 `jdbcQuery` 模式的 Connection |

### 4.2 前端集成点

| 位置 | 操作 |
|------|------|
| `router/index.ts` | 新增 `/sql` 路由 |
| `WorkspaceView.vue` | 添加 SQL 编辑器导航按钮 |
| `SqlView.vue` | 新建页面组件 |
| `components/sql/SqlEditor.vue` | 新建 Monaco Editor 封装 |
| `components/sql/SqlResultPanel.vue` | 新建结果展示组件 |
| `components/sql/SqlHistoryPanel.vue` | 新建历史面板组件 |
| `api/sql.ts` | 新建 API 调用 |
| `types/sql.ts` | 新建 TypeScript 类型 |

### 4.3 无需修改的组件

- `ConnectionView.vue` — 连接页不变
- `ConnectionController.java` — 连接管理不变
- `DatabaseController.java` / `TableController.java` / `DataController.java` — 不变
- `schemaStore.ts` — 状态管理不变
- `DbAdapter` / `MySqlAdapter` — 不需要在 Adapter 中新增 SQL 执行方法（SQL 执行器直接用 JDBC）

---

## 五、实现步骤与顺序

### Step 1：后端基础（约 2 小时）

1. 新建 `src/main/resources/schema.sql`，写入 `sql_history` 表建表语句
2. 在 `application.properties` 添加 `spring.sql.init.mode=always`
3. 新建 `SqlValidator.java` — SQL 安全校验器
4. 新建 `SqlHistoryMapper.java` + `SqlHistoryMapper.xml` — 历史记录 Mapper
5. 新建 DTO/VO：`SqlExecuteRequest`、`SqlExecuteResponse`、`SqlResultColumn`、`SqlResultRow`、`SqlHistoryVO`

### Step 2：后端 Service（约 2 小时）

6. 新建 `SqlService.java` + `SqlServiceImpl.java` — 核心执行逻辑
7. 重点实现：
   - `executeSelect()` — SELECT 语句分页执行
   - `executeShowOrDescribe()` — SHOW/DESCRIBE 执行
   - `buildCountSql()` — COUNT(*) 总数估算
   - `buildPagedSql()` — LIMIT 分页
   - `saveHistoryAsync()` — 异步保存历史

### Step 3：后端 Controller（约 30 分钟）

8. 新建 `SqlController.java` — 三个接口：execute / history / clearHistory

### Step 4：前端基础（约 2 小时）

9. 安装依赖：`npm install monaco-editor`
10. 新建 `api/sql.ts` — API 调用层
11. 新建 `types/sql.ts` — TypeScript 类型

### Step 5：前端组件（约 3 小时）

12. 新建 `SqlEditor.vue` — Monaco Editor 封装
13. 新建 `SqlResultPanel.vue` — 结果展示
14. 新建 `SqlHistoryPanel.vue` — 历史记录侧边栏
15. 新建 `SqlView.vue` — 主页面布局

### Step 6：路由与导航（约 30 分钟）

16. 在 `router/index.ts` 添加 `/sql` 路由
17. 在 `WorkspaceView.vue` 添加 SQL 编辑器入口按钮

### Step 7：联调测试（约 1 小时）

18. 启动前后端，测试以下场景：
    - 基本 `SELECT * FROM table` 查询
    - `SHOW TABLES` 等元数据查询
    - `DESCRIBE table` 表结构查看
    - 禁止 `INSERT` / `UPDATE` / `DELETE` / `DROP` 等
    - 多语句拦截（`SELECT 1; DROP TABLE t`）
    - 大结果集截断（>500 行）
    - 跨库查询（`databaseName` 参数）
    - 历史记录保存和回放
    - Ctrl+Enter 快捷键执行

**预估总工时：约 11-12 小时**

---

## 六、后续优化方向（P1）

以下功能 P0 阶段不做，但设计上预留扩展点：

| 优化项 | 说明 | 实现方式 |
|--------|------|----------|
| SQL 自动补全 | 输入时提示表名、字段名、函数 | 后端新增 `/api/connections/{id}/sql/suggest` 接口，返回当前库的表/字段列表 |
| SQL 格式化 | 格式化 SQL 语句排版 | 前端集成 `sql-formatter` 库（`npm install sql-formatter`） |
| 多标签查询 | 同时打开多个查询编辑器 | 前端使用标签页组件，每个标签维护独立的 SQL 和结果 |
| 查询结果排序 | 点击列头排序 | 前端对结果集进行前端排序（小结果集）或后端 ORDER BY |
| 结果集导出 | 导出 CSV / Excel | 前端使用 `json2csv` 生成 CSV，`SheetJS` 生成 Excel |
| 执行计划展示 | `EXPLAIN` 结果可视化 | 后端对 `EXPLAIN` 结果做结构化解析，前端渲染树形/表格 |
| SQL 书签 | 保存常用查询 | 扩展 `sql_history` 表增加 `bookmarked` 字段，前端书签列表 |
| 查询超时可配置 | 不同查询设置不同超时 | 请求体中增加 `timeoutSeconds` 字段 |

---

## 七、关键技术决策记录

| 决策 | 选择 | 理由 |
|------|------|------|
| SQL 执行方式 | 直接 JDBC（非 Mapper） | 动态 SQL 无法预写 Mapper XML，需要动态读取 ResultSet 元数据 |
| 结果集分页 | 后端 COUNT(*) + LIMIT | 防止大结果集撑爆浏览器内存 |
| 历史记录存储 | 内存 `sql_history` 表 | 与无用户系统一致，单实例部署足够 |
| SQL 校验位置 | 后端严格校验 | 前端校验可绕过，后端是安全底线 |
| 编辑器选择 | Monaco Editor | VS Code 同款，语法高亮和基础补全成熟 |
| 结果集最大行数 | 500 行 | 浏览器 DOM 性能安全上限 |
