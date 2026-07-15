# Web MySQL CRUD 管理工具

基于 `docs` 目录文档完成的第一版初步开发，实现 Spring Boot 3 + MyBatis 后端与 Vue 3 前端。

## 已实现范围

- MySQL 动态连接测试、创建、关闭。
- 数据库列表、新建、修改字符集/排序规则、删除。
- 数据表列表、结构查看、创建、修改表名/备注、删除。
- 表数据分页查询、新增行、按主键修改、按主键删除。
- 统一响应、统一异常、危险操作二次确认。
- SQL 标识符白名单校验、字段类型白名单、字符集/排序规则白名单。
- `Controller -> Service -> DbAdapter -> Mapper -> MySQL` 调用结构。
- MySQL Adapter/Dialect 与 `DbFeature` 预留多数据库扩展点。
- 前端使用 Vue 3 + Element Plus 构建管理台界面。

## MCP 辅助工具

已在本机 Python 环境安装：

```text
mysql-mcp-server==0.4.2
```

命令入口：

```text
D:\Python\Scripts\mysql_mcp_server.exe
```

启用到 Codex MCP 配置前，需要先确认 MySQL 连接信息，并建议创建低权限专用账号。

## 后端启动

```bash
mvn spring-boot:run
```

后端默认端口：

```text
http://localhost:8080
```

## 前端启动

```bash
cd frontend
npm install
npm run dev
```

前端默认端口：

```text
http://localhost:5173
```

Vite 已配置 `/api` 代理到 `http://localhost:8080`。

## 构建验证

```bash
mvn -DskipTests package
cd frontend
npm run build
```

当前版本不包含登录、权限、SQL 编辑器、视图、索引、导入导出和其他数据库实际适配。
