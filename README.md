# Web MySQL 数据库管理工具

本项目是一个前后端分离的数据库管理工具，后端基于 Spring Boot 3 + MyBatis，前端基于 Vue 3 + Vite + Element Plus。当前版本支持连接数据库、管理数据库对象、维护表结构、分页查看与编辑数据，并提供 SQL 编辑器、执行历史和收藏查询等能力。

## 项目结构

```text
webMySQL/
├── src/                 后端源码，包含 Controller、Service、Mapper、数据库适配层
├── frontend/            前端源码，包含页面、组件、接口封装和状态管理
├── docs/                设计文档与最终提交说明文档
├── data/                本地系统数据库文件目录
├── pom.xml              后端 Maven 配置
└── README.md            项目根说明文档
```

## 环境依赖

- JDK 21
- Maven 3.9+
- Node.js 20+
- npm 10+
- 可访问的 MySQL、SQL Server 或达梦数据库实例

## 后端启动

```bash
mvn spring-boot:run
```

后端默认端口：

```text
http://localhost:8080
```

启动后可访问接口文档：

```text
http://localhost:8080/swagger-ui/index.html
http://localhost:8080/v3/api-docs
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

Vite 已配置 `/api` 代理到 `http://127.0.0.1:8080`，本地开发时先启动后端，再启动前端即可。

## 功能介绍

- 连接管理：测试连接、创建连接、关闭连接，支持 MySQL、SQL Server、达梦。
- 数据库管理：查看数据库列表、创建数据库、修改字符集/排序规则、删除数据库、导出 SQL。
- 表结构管理：查看表列表与表详情，创建表，修改表名/备注/字段，删除表。
- 表数据管理：分页查看数据，新增行，按主键修改行，按主键删除行。
- 索引与视图：查看、创建、删除索引和视图。
- SQL 编辑器：执行 SQL，展示结果，保存执行历史，维护收藏查询。
- 安全控制：统一响应结构、统一异常处理、标识符白名单、字段类型白名单、危险删除操作确认。
- 扩展能力：通过 `DbAdapter`、`DbDialect` 和多数据库 Mapper 为不同数据库保留适配入口。

## 构建验证

后端打包：

```bash
mvn -DskipTests package
```

前端构建：

```bash
cd frontend
npm run build
```

后端构建产物位于：

```text
target/webmysql-0.0.1-SNAPSHOT.jar
```

## 相关文档

- `docs/最终提交-02-API接口说明.md`
- `docs/最终提交-03-环境配置说明.md`
- `docs/最终提交-04-核心代码逻辑说明.md`
