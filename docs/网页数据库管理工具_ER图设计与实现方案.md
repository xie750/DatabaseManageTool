# Web 数据库管理工具 ER 图设计与实现方案

> 本文仅整理网页数据库管理工具中的 **ER 图展示与设计功能**，不包含 SQL 编辑器、增删改查执行等其他模块。

---

## 1. 功能目标

ER 图功能不是把数据库结构生成一张静态图片，而是将数据库中的：

- 表；
- 字段；
- 主键；
- 外键；
- 表之间的引用关系；

转换成可交互的网页图形。

目标效果应包括：

- 展示数据库中的全部表；
- 展示每张表的字段和数据类型；
- 标记主键、外键、自增字段、非空字段；
- 将外键字段连接到被引用表的主键字段；
- 支持拖拽表节点；
- 支持画布缩放和平移；
- 支持自动布局；
- 支持保存用户调整后的布局；
- 支持搜索、高亮和筛选关联表；
- 后期可扩展为可编辑的 ER 设计器。

---

## 2. 推荐技术方案

### 2.1 前端

推荐：

```text
Vue 3
AntV X6
ELK.js
Element Plus
```

各工具职责：

| 工具 | 作用 |
|---|---|
| Vue 3 | 页面和组件开发 |
| AntV X6 | 绘制表节点、字段端口、关系线及画布交互 |
| ELK.js | 自动计算表节点的位置和层次布局 |
| Element Plus | 工具栏、弹窗、表单、菜单等界面组件 |

### 2.2 后端

推荐：

```text
Spring Boot
JDBC
DatabaseMetaData
数据库适配器模式
```

各模块职责：

| 模块 | 作用 |
|---|---|
| Spring Boot | 提供 ER 图元数据接口 |
| JDBC | 连接 MySQL、SQL Server、达梦等数据库 |
| DatabaseMetaData | 获取表、字段、主键和外键信息 |
| 数据库适配器 | 处理不同数据库的元数据和方言差异 |

### 2.3 系统内部数据库

用于保存用户的 ER 图布局和逻辑关系：

```text
er_diagram
er_diagram_node
er_logical_relation
er_change_history
```

---

## 3. 总体实现流程

```text
用户选择数据库
      ↓
前端请求 ER 图数据
      ↓
后端连接目标数据库
      ↓
读取表、字段、主键和外键
      ↓
转换成统一 JSON 数据
      ↓
前端创建表节点与字段端口
      ↓
ELK.js 自动计算节点坐标
      ↓
AntV X6 绘制节点和关系线
      ↓
用户拖动和调整布局
      ↓
保存布局到系统数据库
```

---

## 4. ER 图页面设计

推荐页面结构：

```text
┌────────────────────────────────────────────────────────────┐
│ ER图：data9  搜索  自动布局  刷新  保存  导出  适应画布    │
├──────────────┬─────────────────────────────────────────────┤
│ 数据库对象树   │                                             │
│              │                ER 图画布                     │
│ data9        │                                             │
│ ├ major      │      ┌──────────┐    ┌──────────────┐      │
│ ├ class      │      │ teacher  │───→│ teacher_class│      │
│ ├ teacher    │      └──────────┘    └──────────────┘      │
│ ├ student    │                                             │
│ └ course     │                                             │
├──────────────┴─────────────────────────────────────────────┤
│ 8 张表 · 7 个外键 · 缩放 100% · 已保存                     │
└────────────────────────────────────────────────────────────┘
```

推荐工具栏功能：

- 刷新数据库结构；
- 自动布局；
- 保存布局；
- 适应画布；
- 放大；
- 缩小；
- 展开全部字段；
- 折叠全部字段；
- 只显示关联表；
- 导出 PNG；
- 导出 SVG。

---

## 5. 表节点设计

每张数据库表对应一个节点。

建议样式：

```text
┌──────────────────────────────┐
│ student                      │
├──────────────────────────────┤
│ 🔑 student_id  varchar(20)   │
│    name        varchar(30)   │
│    gender      char(1)       │
└──────────────────────────────┘
```

### 5.1 节点中应显示的信息

- 表名；
- 表注释；
- 字段名；
- 字段类型；
- 主键标识；
- 外键标识；
- 是否允许为空；
- 是否自增；
- 字段注释。

### 5.2 字段图标建议

```text
🔑 主键
🔗 外键
↑  自增
N  NOT NULL
```

正式界面中可以使用图标组件替代 Emoji。

### 5.3 节点高度

节点高度根据字段数量动态计算：

```ts
const HEADER_HEIGHT = 36;
const ROW_HEIGHT = 28;

function calculateNodeHeight(columnCount: number) {
  return HEADER_HEIGHT + columnCount * ROW_HEIGHT;
}
```

---

## 6. 关系线设计

关系线必须连接到具体字段，不能只连接表节点中心。

例如：

```text
student_course.student_id
        ↓
student.student_id
```

### 6.1 字段端口

每个字段左右两侧都设置一个端口：

```text
student.student_id:left
student.student_id:right
```

字段唯一 ID：

```ts
function getColumnPortId(
  tableName: string,
  columnName: string
) {
  return `${tableName}.${columnName}`;
}
```

### 6.2 连线方向

根据节点相对位置自动选择端口：

```text
父表在右侧：
子表右端口 → 父表左端口

父表在左侧：
子表左端口 → 父表右端口
```

### 6.3 连线样式

推荐：

- 使用直角折线；
- 使用圆角转折；
- 显示外键名称；
- 支持高亮；
- 支持鼠标悬停显示详细信息；
- 尽量减少交叉；
- 真外键使用实线；
- 逻辑关系使用虚线。

---

## 7. 数据来源

ER 图使用的是数据库元数据，不是业务数据。

不能通过：

```sql
SELECT * FROM student;
```

生成 ER 图。

需要读取：

- 数据库中的表；
- 每张表的字段；
- 字段类型；
- 主键；
- 外键；
- 外键引用关系；
- 更新规则；
- 删除规则。

---

## 8. 后端统一数据结构

前端不要直接连接数据库，也不要自己查询系统表。

后端应返回统一 JSON：

```json
{
  "connectionId": 1,
  "database": "data9",
  "tables": [
    {
      "id": "table:student",
      "name": "student",
      "comment": "学生表",
      "x": 100,
      "y": 200,
      "width": 260,
      "collapsed": false,
      "columns": [
        {
          "id": "student.student_id",
          "name": "student_id",
          "dataType": "varchar(20)",
          "nullable": false,
          "primaryKey": true,
          "foreignKey": false,
          "autoIncrement": false,
          "comment": "学生编号"
        },
        {
          "id": "student.name",
          "name": "name",
          "dataType": "varchar(30)",
          "nullable": true,
          "primaryKey": false,
          "foreignKey": false,
          "autoIncrement": false,
          "comment": "学生姓名"
        }
      ]
    }
  ],
  "relations": [
    {
      "id": "fk_student_course_student",
      "name": "student_course_ibfk_1",
      "sourceTable": "student_course",
      "sourceColumn": "student_id",
      "targetTable": "student",
      "targetColumn": "student_id",
      "updateRule": "CASCADE",
      "deleteRule": "RESTRICT",
      "relationType": "PHYSICAL"
    }
  ]
}
```

前端只处理统一格式，不需要关心当前连接的是 MySQL、SQL Server 还是达梦。

---

## 9. MySQL 元数据读取

### 9.1 查询表

```sql
SELECT
    TABLE_NAME,
    TABLE_COMMENT,
    TABLE_ROWS,
    ENGINE
FROM INFORMATION_SCHEMA.TABLES
WHERE TABLE_SCHEMA = ?
  AND TABLE_TYPE = 'BASE TABLE'
ORDER BY TABLE_NAME;
```

### 9.2 查询字段

```sql
SELECT
    TABLE_NAME,
    COLUMN_NAME,
    COLUMN_TYPE,
    DATA_TYPE,
    IS_NULLABLE,
    COLUMN_DEFAULT,
    COLUMN_KEY,
    EXTRA,
    COLUMN_COMMENT,
    ORDINAL_POSITION
FROM INFORMATION_SCHEMA.COLUMNS
WHERE TABLE_SCHEMA = ?
ORDER BY TABLE_NAME, ORDINAL_POSITION;
```

常用判断：

```text
COLUMN_KEY = 'PRI'
表示主键

EXTRA 包含 auto_increment
表示自增字段
```

### 9.3 查询外键

```sql
SELECT
    k.CONSTRAINT_NAME,
    k.TABLE_NAME AS SOURCE_TABLE,
    k.COLUMN_NAME AS SOURCE_COLUMN,
    k.REFERENCED_TABLE_NAME AS TARGET_TABLE,
    k.REFERENCED_COLUMN_NAME AS TARGET_COLUMN,
    k.ORDINAL_POSITION,
    r.UPDATE_RULE,
    r.DELETE_RULE
FROM INFORMATION_SCHEMA.KEY_COLUMN_USAGE k
LEFT JOIN INFORMATION_SCHEMA.REFERENTIAL_CONSTRAINTS r
    ON r.CONSTRAINT_SCHEMA = k.CONSTRAINT_SCHEMA
   AND r.CONSTRAINT_NAME = k.CONSTRAINT_NAME
   AND r.TABLE_NAME = k.TABLE_NAME
WHERE k.CONSTRAINT_SCHEMA = ?
  AND k.REFERENCED_TABLE_NAME IS NOT NULL
ORDER BY
    k.TABLE_NAME,
    k.CONSTRAINT_NAME,
    k.ORDINAL_POSITION;
```

---

## 10. 多数据库元数据读取

为了支持 MySQL、SQL Server、达梦等数据库，推荐优先使用 JDBC 的：

```java
DatabaseMetaData
```

常用方法：

```java
getTables()
getColumns()
getPrimaryKeys()
getImportedKeys()
getExportedKeys()
getIndexInfo()
```

### 10.1 元数据读取接口

```java
public interface DatabaseMetadataReader {

    List<TableMetadata> getTables(
        Connection connection,
        String catalog,
        String schema
    );

    List<ColumnMetadata> getColumns(
        Connection connection,
        String catalog,
        String schema,
        String tableName
    );

    List<PrimaryKeyMetadata> getPrimaryKeys(
        Connection connection,
        String catalog,
        String schema,
        String tableName
    );

    List<ForeignKeyMetadata> getForeignKeys(
        Connection connection,
        String catalog,
        String schema,
        String tableName
    );
}
```

### 10.2 具体实现

```text
JdbcMetadataReader
MySqlMetadataReader
SqlServerMetadataReader
DamengMetadataReader
```

建议：

1. 优先使用 JDBC 通用方法；
2. 某些驱动返回不完整时；
3. 再使用对应数据库的系统表补充。

---

## 11. Java 读取外键示例

```java
public List<ForeignKeyInfo> getForeignKeys(
        Connection connection,
        String catalog,
        String schema,
        String tableName
) throws SQLException {

    DatabaseMetaData metadata = connection.getMetaData();
    List<ForeignKeyInfo> result = new ArrayList<>();

    try (ResultSet rs = metadata.getImportedKeys(
            catalog,
            schema,
            tableName
    )) {
        while (rs.next()) {
            ForeignKeyInfo foreignKey = new ForeignKeyInfo();

            foreignKey.setName(rs.getString("FK_NAME"));
            foreignKey.setSourceTable(
                rs.getString("FKTABLE_NAME")
            );
            foreignKey.setSourceColumn(
                rs.getString("FKCOLUMN_NAME")
            );
            foreignKey.setTargetTable(
                rs.getString("PKTABLE_NAME")
            );
            foreignKey.setTargetColumn(
                rs.getString("PKCOLUMN_NAME")
            );
            foreignKey.setKeySequence(
                rs.getShort("KEY_SEQ")
            );
            foreignKey.setUpdateRule(
                rs.getShort("UPDATE_RULE")
            );
            foreignKey.setDeleteRule(
                rs.getShort("DELETE_RULE")
            );

            result.add(foreignKey);
        }
    }

    return result;
}
```

### 11.1 加载完整 ER 模型

```java
public SchemaErModel loadErModel(
        Connection connection,
        String catalog,
        String schema
) throws SQLException {

    List<TableMetadata> tables =
        metadataReader.getTables(connection, catalog, schema);

    List<RelationMetadata> relations = new ArrayList<>();

    for (TableMetadata table : tables) {
        table.setColumns(
            metadataReader.getColumns(
                connection,
                catalog,
                schema,
                table.getName()
            )
        );

        table.setPrimaryKeys(
            metadataReader.getPrimaryKeys(
                connection,
                catalog,
                schema,
                table.getName()
            )
        );

        relations.addAll(
            metadataReader.getForeignKeys(
                connection,
                catalog,
                schema,
                table.getName()
            )
        );
    }

    return new SchemaErModel(tables, relations);
}
```

---

## 12. AntV X6 画布初始化

安装：

```bash
npm install @antv/x6
npm install elkjs
```

初始化：

```ts
import { Graph } from '@antv/x6';

const graph = new Graph({
  container: document.getElementById('er-container')!,
  autoResize: true,

  background: {
    color: '#f4f6f8'
  },

  grid: {
    visible: true,
    size: 10
  },

  panning: {
    enabled: true
  },

  mousewheel: {
    enabled: true,
    modifiers: ['ctrl', 'meta'],
    minScale: 0.25,
    maxScale: 2.5
  },

  selecting: {
    enabled: true,
    multiple: true,
    rubberband: true
  },

  connecting: {
    allowBlank: false,
    allowLoop: false,
    allowNode: false,

    router: {
      name: 'manhattan'
    },

    connector: {
      name: 'rounded'
    }
  }
});
```

---

## 13. 添加关系线

```ts
function addRelationEdge(relation: ErRelation) {
  graph.addEdge({
    id: relation.id,

    source: {
      cell: `table:${relation.sourceTable}`,
      port: `${relation.sourceTable}.${relation.sourceColumn}:right`
    },

    target: {
      cell: `table:${relation.targetTable}`,
      port: `${relation.targetTable}.${relation.targetColumn}:left`
    },

    router: {
      name: 'manhattan',
      args: {
        padding: 20
      }
    },

    connector: {
      name: 'rounded',
      args: {
        radius: 6
      }
    },

    labels: [
      {
        attrs: {
          label: {
            text: relation.name,
            fontSize: 11
          }
        }
      }
    ],

    attrs: {
      line: {
        strokeWidth: 1.5,
        targetMarker: {
          name: 'classic',
          size: 7
        }
      }
    }
  });
}
```

真实项目中要根据节点位置动态确定使用左端口还是右端口。

---

## 14. ELK.js 自动布局

### 14.1 作用

AntV X6 负责绘图和交互。

ELK.js 负责自动计算：

- 每个表节点的横坐标；
- 每个表节点的纵坐标；
- 表之间的层次关系；
- 节点间距；
- 关系线的整体走向。

### 14.2 布局数据

```ts
const elkGraph = {
  id: 'root',

  layoutOptions: {
    'elk.algorithm': 'layered',
    'elk.direction': 'RIGHT',
    'elk.edgeRouting': 'ORTHOGONAL',
    'elk.spacing.nodeNode': '50',
    'elk.layered.spacing.nodeNodeBetweenLayers': '100'
  },

  children: tables.map((table) => ({
    id: `table:${table.name}`,
    width: 260,
    height: calculateNodeHeight(table.columns.length)
  })),

  edges: relations.map((relation) => ({
    id: relation.id,
    sources: [`table:${relation.sourceTable}`],
    targets: [`table:${relation.targetTable}`]
  }))
};
```

### 14.3 执行布局

```ts
import ELK from 'elkjs/lib/elk.bundled.js';

const elk = new ELK();

const layoutResult = await elk.layout(elkGraph);

layoutResult.children?.forEach((item) => {
  const node = graph.getCellById(item.id);

  if (node && item.x !== undefined && item.y !== undefined) {
    node.position(item.x, item.y);
  }
});
```

自动适应画布：

```ts
graph.zoomToFit({
  padding: 40,
  maxScale: 1
});
```

---

## 15. 保存用户布局

不能每次打开都重新自动布局，否则用户调整的位置会丢失。

打开 ER 图时：

```text
存在已保存坐标
→ 使用保存坐标

不存在已保存坐标
→ 使用 ELK 自动布局
```

### 15.1 ER 图表

```sql
CREATE TABLE er_diagram (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    connection_id BIGINT NOT NULL,
    database_name VARCHAR(128) NOT NULL,
    diagram_name VARCHAR(128) NOT NULL,
    created_by BIGINT,
    created_at DATETIME,
    updated_at DATETIME
);
```

### 15.2 节点布局表

```sql
CREATE TABLE er_diagram_node (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    diagram_id BIGINT NOT NULL,
    table_name VARCHAR(128) NOT NULL,
    position_x DECIMAL(12, 2) NOT NULL,
    position_y DECIMAL(12, 2) NOT NULL,
    node_width DECIMAL(12, 2),
    node_height DECIMAL(12, 2),
    collapsed TINYINT DEFAULT 0,
    UNIQUE KEY uk_diagram_table (
        diagram_id,
        table_name
    )
);
```

### 15.3 保存接口

```http
PUT /api/er-diagrams/{diagramId}/layout
```

请求：

```json
{
  "nodes": [
    {
      "tableName": "student",
      "x": 420,
      "y": 610,
      "width": 260,
      "height": 180,
      "collapsed": false
    }
  ]
}
```

---

## 16. 真实外键和逻辑关系

很多数据库项目没有真正创建外键，只是在字段命名上存在关联。

例如：

```text
student.student_id
student_course.student_id
```

如果数据库中没有外键约束，后端通过元数据无法读取到关系。

因此应区分两类关系。

### 16.1 物理外键

数据库中真实存在：

```text
实线
显示外键名称
显示删除规则和更新规则
```

### 16.2 逻辑关系

数据库中不存在，由用户确认或系统推测：

```text
虚线
灰色
标注“逻辑关系”
```

系统可以提示：

```text
可能存在关联：

student_course.student_id
→ student.student_id

是否保存为逻辑关系？
```

但不能直接认定，因为同名字段不一定代表真实关联。

### 16.3 逻辑关系表

```sql
CREATE TABLE er_logical_relation (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    diagram_id BIGINT NOT NULL,
    source_table VARCHAR(128) NOT NULL,
    source_column VARCHAR(128) NOT NULL,
    target_table VARCHAR(128) NOT NULL,
    target_column VARCHAR(128) NOT NULL,
    relation_name VARCHAR(128),
    confirmed_by BIGINT,
    created_at DATETIME
);
```

---

## 17. 浏览模式与设计模式

ER 图建议分成两个模式。

### 17.1 浏览模式

第一版先做浏览模式。

功能：

- 查看表；
- 查看字段；
- 查看主键；
- 查看外键；
- 查看表关系；
- 拖动节点；
- 缩放和平移；
- 自动布局；
- 搜索；
- 高亮关联表；
- 保存布局；
- 导出图片。

浏览模式只读，不修改数据库结构。

### 17.2 设计模式

后期扩展：

- 新建表；
- 新增字段；
- 修改字段；
- 删除字段；
- 拖线建立外键；
- 删除外键；
- 生成 DDL；
- 预览变更；
- 确认后执行。

正确流程：

```text
用户在 ER 图中修改
      ↓
只修改前端草稿
      ↓
点击“应用变更”
      ↓
后端生成 ALTER TABLE
      ↓
展示 SQL 预览
      ↓
风险提示
      ↓
用户二次确认
      ↓
执行数据库变更
      ↓
重新读取数据库结构
```

不能做到：

```text
拖一条线
→ 立即修改生产数据库
```

---

## 18. 表数量较多时的处理

数据库表较多时不能全部无差别展示。

建议增加：

- 按表名搜索；
- 按模块分组；
- 按表名前缀筛选；
- 隐藏无关联表；
- 只显示选中表的一层关系；
- 显示选中表的两层关系；
- 折叠字段，只显示表名；
- 手动选择加入 ER 图的表；
- 其他无关表降低透明度。

例如：

```text
选中 student
→ 高亮 student
→ 高亮 student_course
→ 高亮 course
→ 其他表变淡
```

---

## 19. 右键菜单建议

表节点右键菜单：

```text
查看表数据
打开表结构
新建查询
显示直接关联
显示全部关联
从图中移除
复制表名
生成建表 SQL
```

关系线右键菜单：

```text
查看外键详情
定位源字段
定位目标字段
删除逻辑关系
生成外键 SQL
```

---

## 20. 后端接口设计

### 20.1 获取完整 ER 模型

```http
GET /api/connections/{connectionId}/databases/{database}/er-model
```

### 20.2 新建 ER 图

```http
POST /api/er-diagrams
```

### 20.3 获取保存后的 ER 图

```http
GET /api/er-diagrams/{diagramId}
```

### 20.4 保存布局

```http
PUT /api/er-diagrams/{diagramId}/layout
```

### 20.5 新增逻辑关系

```http
POST /api/er-diagrams/{diagramId}/logical-relations
```

### 20.6 删除逻辑关系

```http
DELETE /api/er-diagrams/{diagramId}/logical-relations/{relationId}
```

### 20.7 预览结构变更 SQL

```http
POST /api/er-diagrams/{diagramId}/ddl-preview
```

### 20.8 应用结构变更

```http
POST /api/er-diagrams/{diagramId}/apply
```

---

## 21. 推荐模块划分

### 21.1 前端模块

```text
ErDiagramPage
ErToolbar
ErCanvas
ErTableNode
ErColumnRow
ErRelationEdge
ErObjectTree
ErSearchPanel
ErMiniMap
ErExportService
ErLayoutService
```

### 21.2 后端模块

```text
ErDiagramController
ErMetadataService
ErLayoutService
ErDiagramService
ErLogicalRelationService
ErDdlService
DatabaseMetadataReader
DatabaseAdapter
```

---

## 22. 开发顺序

### 第一阶段：只读 ER 图

完成：

```text
读取表
读取字段
读取主键
读取外键
X6 绘制表节点
X6 绘制字段级关系线
支持缩放和平移
```

验收标准：

- 能准确展示一个数据库中的表；
- 字段和类型正确；
- 主键外键标识正确；
- 外键关系连接正确。

### 第二阶段：完善可用性

增加：

```text
ELK 自动布局
保存节点坐标
表搜索
字段折叠
关联高亮
刷新结构
导出 PNG
导出 SVG
```

### 第三阶段：逻辑关系

增加：

```text
人工拖线
逻辑关系校验
逻辑关系虚线展示
逻辑关系保存
字段名称关联建议
```

### 第四阶段：ER 设计器

增加：

```text
新增表
修改字段
新建外键
删除外键
DDL 预览
风险检查
应用变更
结构版本记录
```

---

## 23. 第一版建议范围

第一版不要直接复制完整 Navicat。

建议先实现：

```text
选择数据库
→ 读取表、字段、主键、外键
→ 生成表节点
→ 生成字段级关系线
→ 自动布局
→ 支持拖动和缩放
→ 保存布局
→ 支持搜索和高亮
```

第一版暂不实现：

- 修改表结构；
- 新建字段；
- 删除字段；
- 拖线直接创建真实外键；
- 自动执行 DDL；
- 多人协作编辑；
- 复杂版本管理。

---

## 24. 关键注意事项

### 24.1 不要让前端直接查询数据库

数据库账号和密码只能保存在后端。

### 24.2 不要只依赖表名和字段名猜关系

字段名相同不代表一定有关联。

### 24.3 不要每次打开都重新布局

用户调整后必须保存坐标。

### 24.4 不要把所有数据库写死成 MySQL

应使用统一 ER 模型和数据库适配器。

### 24.5 不要拖线后立即修改数据库

必须先生成 DDL、预览、确认，再执行。

### 24.6 大数据库不能一次全部展开

需要搜索、筛选、折叠和按关系加载。

---

## 25. 最终推荐方案

```text
前端
Vue 3
AntV X6
ELK.js
Element Plus

后端
Spring Boot
JDBC DatabaseMetaData
数据库适配器

数据存储
er_diagram
er_diagram_node
er_logical_relation
er_change_history
```

核心链路：

```text
用户选择数据库
      ↓
后端读取数据库元数据
      ↓
生成统一 tables 和 relations
      ↓
前端生成表节点和字段端口
      ↓
ELK 自动计算布局
      ↓
X6 绘制 ER 图
      ↓
用户调整节点位置
      ↓
保存布局
```

第一版的核心目标是：

> 准确读取数据库中的表、字段、主键和外键，并生成可拖动、可缩放、可自动布局、可保存位置的网页 ER 图。

---

## 26. 当前项目落地补充

结合现有工作台界面，ER 图入口不单独新开一个页面，而是放在对象浏览区域底部状态栏中，作为“表”的另一种展示方式。

### 26.1 展示模式关系

当前“表”对象有两种展示状态：

```text
列表视图（默认）
ER 图视图
```

两者展示的是同一个数据库下的同一批表，只是展示方式不同：

- 列表视图：按对象列表展示表名、说明、行数和更新时间；
- ER 图视图：按图形节点展示表、字段、主键、外键以及表之间关系；
- 用户刚进入对象浏览时默认仍是列表视图；
- 用户点击底部状态栏中的 ER 图按钮后，才切换到 ER 图视图；
- 点击底部状态栏中的列表按钮，可回到原对象列表。

这里的 ER 图不是新的对象类型，也不是替代“表列表”，而是“表列表”的图形化展示状态。

### 26.2 前端入口位置

入口位于主工作区底部状态栏，参考 Navicat 的底部视图切换区域：

```text
左侧：当前表数量
中间：当前连接 / 当前数据库
右侧：列表视图按钮、ER 图视图按钮
```

状态栏只在以下条件满足时显示：

- 当前处于“对象浏览”工作区；
- 当前打开的是“表”对象文件夹；
- 已经选中数据库；
- 当前不是单张表详情页或 SQL 编辑器页。

### 26.3 第一版已经明确的交互

第一版 ER 图视图需要具备：

- 读取当前库全部表；
- 展示每张表的字段；
- 标识主键、外键、自增、非空；
- 展示真实外键关系线；
- 支持搜索表名、字段名、注释；
- 支持点击表节点并同步选中当前表；
- 支持双击表节点打开表详情；
- 支持拖动表节点；
- 支持缩放与自动排列；
- 保持列表视图为默认入口。

### 26.4 第一版暂不做的内容

为了避免把浏览模式和设计器混在一起，第一版暂不做：

- 在 ER 图中新增表；
- 在 ER 图中修改字段；
- 拖线后直接创建真实外键；
- 保存自定义布局到系统数据库；
- 导出 PNG / SVG；
- 逻辑关系人工确认与保存。

这些能力放到后续阶段逐步扩展。

### 26.5 当前实现接口

当前项目新增只读接口：

```http
GET /api/connections/{connectionId}/databases/{databaseName}/er-model
```

接口返回：

- `tables`：表节点数据；
- `tables[].columns`：字段数据；
- `relations`：真实外键关系；
- `relationType = PHYSICAL`：表示数据库中真实存在的外键。

前端通过该接口渲染 ER 图，不直接查询数据库，也不根据字段同名擅自推断关系。

### 26.6 当前验收标准

第一版验收时重点检查：

- 刚进入对象浏览时仍然是列表视图；
- 底部状态栏能在列表视图和 ER 图视图之间切换；
- ER 图中表数量与当前库表列表一致；
- 字段、字段类型、主键、自增、非空标识正确；
- 真实外键能显示为关系线；
- 无真实外键时不伪造关系；
- 点击 ER 表节点能同步选中表；
- 双击 ER 表节点能打开表详情；
- 切回列表视图后原对象列表功能不受影响。
