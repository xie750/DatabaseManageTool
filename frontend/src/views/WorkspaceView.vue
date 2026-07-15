<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue';
import { useRouter } from 'vue-router';
import {
  CirclePlus,
  Collection,
  Coin,
  Delete,
  EditPen,
  Grid,
  Refresh,
  SwitchButton,
  Tickets
} from '@element-plus/icons-vue';
import { ElMessage, ElMessageBox } from 'element-plus';
import { closeConnection } from '../api/connection';
import { createDatabase, dropDatabase, listDatabases, updateDatabase } from '../api/database';
import { createTable, dropTable, getTable, listTables } from '../api/table';
import { deleteRow, insertRow, pageRows, updateRow } from '../api/data';
import { connectionStore, setConnection } from '../stores/connectionStore';
import { schemaStore, selectDatabase, selectTable } from '../stores/schemaStore';
import type { ColumnDefinition, CreateTableRequest } from '../types/table';
import type { RowData } from '../types/data';

type TreeNode = {
  id: string;
  label: string;
  type: 'database' | 'table';
  databaseName: string;
  tableName?: string;
  children?: TreeNode[];
};

const router = useRouter();
const loading = ref(false);
const activeTab = ref('structure');
const databaseDialog = ref(false);
const databaseDialogMode = ref<'create' | 'edit'>('create');
const tableDialog = ref(false);
const rowDialog = ref(false);
const rowDialogMode = ref<'create' | 'edit'>('create');
const editingRow = ref<RowData | null>(null);

const databaseForm = reactive({
  databaseName: '',
  charset: 'utf8mb4',
  collation: 'utf8mb4_general_ci'
});

const tableForm = reactive<CreateTableRequest>({
  tableName: '',
  comment: '',
  columns: []
});

const rowForm = reactive<RowData>({});

const typeOptions = ['int', 'bigint', 'decimal', 'double', 'varchar', 'char', 'text', 'longtext', 'date', 'datetime', 'timestamp', 'time', 'boolean'];
const connection = computed(() => connectionStore.connection);
const primaryKey = computed(() => schemaStore.tableDetail?.columns.find((column) => column.primaryKey)?.name || '');
const hasPrimaryKey = computed(() => Boolean(primaryKey.value));
const treeProps = { children: 'children', label: 'label' };

const treeData = computed<TreeNode[]>(() => schemaStore.databases.map((database) => ({
  id: `db:${database.name}`,
  label: database.name,
  type: 'database',
  databaseName: database.name,
  children: database.name === schemaStore.currentDatabase
    ? schemaStore.tables.map((table) => ({
      id: `table:${database.name}.${table.name}`,
      label: table.name,
      type: 'table',
      databaseName: database.name,
      tableName: table.name
    }))
    : []
})));

function newColumn(): ColumnDefinition {
  return {
    name: '',
    dataType: 'varchar',
    length: 50,
    precision: null,
    scale: null,
    primaryKey: false,
    autoIncrement: false,
    nullable: true,
    defaultValue: null,
    comment: ''
  };
}

function resetTableForm() {
  tableForm.tableName = '';
  tableForm.comment = '';
  tableForm.columns = [newColumn()];
}

function setRowForm(row?: RowData | null) {
  Object.keys(rowForm).forEach((key) => delete rowForm[key]);
  for (const column of schemaStore.tableDetail?.columns || []) {
    if (rowDialogMode.value === 'create' && column.autoIncrement) continue;
    rowForm[column.name] = row?.[column.name] ?? '';
  }
}

async function guarded(action: () => Promise<void>, success?: string) {
  loading.value = true;
  try {
    await action();
    if (success) ElMessage.success(success);
  } catch (error) {
    ElMessage.error((error as Error).message);
  } finally {
    loading.value = false;
  }
}

async function refreshDatabases() {
  if (!connection.value) return;
  await guarded(async () => {
    schemaStore.databases = await listDatabases(connection.value!.connectionId);
    if (schemaStore.currentDatabase) {
      schemaStore.tables = await listTables(connection.value!.connectionId, schemaStore.currentDatabase);
    }
  });
}

async function chooseDatabase(databaseName: string) {
  if (!connection.value) return;
  await guarded(async () => {
    selectDatabase(databaseName);
    schemaStore.tables = await listTables(connection.value!.connectionId, databaseName);
    activeTab.value = 'structure';
  });
}

async function chooseTable(tableName: string) {
  if (!connection.value || !schemaStore.currentDatabase) return;
  await guarded(async () => {
    selectTable(tableName);
    schemaStore.tableDetail = await getTable(connection.value!.connectionId, schemaStore.currentDatabase, tableName);
    schemaStore.rows = await pageRows(connection.value!.connectionId, schemaStore.currentDatabase, tableName, 1, 20);
    activeTab.value = 'data';
  });
}

async function handleTableRowClick(row: { name: string }) {
  await chooseTable(row.name);
}

async function handleTreeClick(node: TreeNode) {
  if (node.type === 'database') {
    await chooseDatabase(node.databaseName);
  } else if (node.tableName) {
    if (node.databaseName !== schemaStore.currentDatabase) {
      await chooseDatabase(node.databaseName);
    }
    await chooseTable(node.tableName);
  }
}

function openDatabaseDialog(mode: 'create' | 'edit') {
  databaseDialogMode.value = mode;
  databaseForm.databaseName = mode === 'edit' ? schemaStore.currentDatabase : '';
  databaseForm.charset = 'utf8mb4';
  databaseForm.collation = 'utf8mb4_general_ci';
  databaseDialog.value = true;
}

async function submitDatabase() {
  if (!connection.value) return;
  await guarded(async () => {
    if (databaseDialogMode.value === 'create') {
      await createDatabase(connection.value!.connectionId, databaseForm);
    } else {
      await ElMessageBox.confirm('确认修改当前数据库字符集和排序规则？', '高危操作确认', { type: 'warning' });
      await updateDatabase(connection.value!.connectionId, schemaStore.currentDatabase, {
        charset: databaseForm.charset,
        collation: databaseForm.collation,
        confirm: true
      });
    }
    databaseDialog.value = false;
    await refreshDatabases();
  }, '数据库配置已保存');
}

async function removeDatabase() {
  if (!connection.value || !schemaStore.currentDatabase) return;
  await guarded(async () => {
    await ElMessageBox.confirm(`确认删除数据库 ${schemaStore.currentDatabase}？该操作不可恢复。`, '删除数据库', {
      type: 'error',
      confirmButtonText: '确认删除',
      confirmButtonClass: 'el-button--danger'
    });
    await dropDatabase(connection.value!.connectionId, schemaStore.currentDatabase);
    selectDatabase('');
    schemaStore.tables = [];
    await refreshDatabases();
  }, '数据库已删除');
}

async function submitTable() {
  if (!connection.value || !schemaStore.currentDatabase) return;
  await guarded(async () => {
    await createTable(connection.value!.connectionId, schemaStore.currentDatabase, JSON.parse(JSON.stringify(tableForm)));
    tableDialog.value = false;
    schemaStore.tables = await listTables(connection.value!.connectionId, schemaStore.currentDatabase);
  }, '数据表已创建');
}

async function removeTable() {
  if (!connection.value || !schemaStore.currentDatabase || !schemaStore.currentTable) return;
  await guarded(async () => {
    await ElMessageBox.confirm(`确认删除数据表 ${schemaStore.currentTable}？`, '删除数据表', {
      type: 'error',
      confirmButtonText: '确认删除',
      confirmButtonClass: 'el-button--danger'
    });
    await dropTable(connection.value!.connectionId, schemaStore.currentDatabase, schemaStore.currentTable);
    schemaStore.currentTable = '';
    schemaStore.tableDetail = null;
    schemaStore.rows = { page: 1, pageSize: 20, total: 0, records: [] };
    schemaStore.tables = await listTables(connection.value!.connectionId, schemaStore.currentDatabase);
  }, '数据表已删除');
}

async function refreshRows(page = schemaStore.rows.page) {
  if (!connection.value || !schemaStore.currentDatabase || !schemaStore.currentTable) return;
  await guarded(async () => {
    schemaStore.rows = await pageRows(connection.value!.connectionId, schemaStore.currentDatabase, schemaStore.currentTable, page, schemaStore.rows.pageSize);
  });
}

function openRowDialog(mode: 'create' | 'edit', row: RowData | null = null) {
  rowDialogMode.value = mode;
  editingRow.value = row;
  setRowForm(row);
  rowDialog.value = true;
}

async function submitRow() {
  if (!connection.value || !schemaStore.currentDatabase || !schemaStore.currentTable) return;
  await guarded(async () => {
    const row = { ...rowForm };
    if (rowDialogMode.value === 'create') {
      await insertRow(connection.value!.connectionId, schemaStore.currentDatabase, schemaStore.currentTable, { row });
    } else {
      await updateRow(connection.value!.connectionId, schemaStore.currentDatabase, schemaStore.currentTable, {
        primaryKey: primaryKey.value,
        primaryValue: editingRow.value?.[primaryKey.value],
        row,
        confirm: true
      });
    }
    rowDialog.value = false;
    await refreshRows();
  }, '行数据已保存');
}

async function removeRow(row: RowData) {
  if (!connection.value || !schemaStore.currentDatabase || !schemaStore.currentTable || !primaryKey.value) return;
  await guarded(async () => {
    await ElMessageBox.confirm('确认删除这行数据？', '删除行数据', {
      type: 'error',
      confirmButtonText: '确认删除',
      confirmButtonClass: 'el-button--danger'
    });
    await deleteRow(connection.value!.connectionId, schemaStore.currentDatabase, schemaStore.currentTable, {
      primaryKey: primaryKey.value,
      primaryValue: row[primaryKey.value],
      confirm: true
    });
    await refreshRows();
  }, '行数据已删除');
}

function addColumn() {
  tableForm.columns.push(newColumn());
}

function removeColumn(index: number) {
  if (tableForm.columns.length > 1) {
    tableForm.columns.splice(index, 1);
  }
}

async function logout() {
  if (connection.value) {
    await closeConnection(connection.value.connectionId).catch(() => undefined);
  }
  setConnection(null);
  await router.push('/');
}

onMounted(async () => {
  if (!connection.value) {
    await router.push('/');
    return;
  }
  await refreshDatabases();
});
</script>

<template>
  <el-container class="workbench">
    <el-aside width="300px" class="workbench-sidebar">
      <div class="sidebar-brand">
        <el-icon><Coin /></el-icon>
        <div>
          <strong>Web MySQL</strong>
          <span>Database Console</span>
        </div>
      </div>
      <div class="sidebar-actions">
        <el-button :icon="Refresh" :loading="loading" @click="refreshDatabases">刷新库表</el-button>
        <el-button type="primary" :icon="CirclePlus" @click="openDatabaseDialog('create')">新建库</el-button>
      </div>
      <el-scrollbar class="schema-tree-scroll">
        <el-tree
          :data="treeData"
          :props="treeProps"
          node-key="id"
          highlight-current
          default-expand-all
          empty-text="暂无数据库"
          @node-click="handleTreeClick"
        >
          <template #default="{ data }">
            <span class="tree-node">
              <el-icon v-if="data.type === 'database'"><Coin /></el-icon>
              <el-icon v-else><Collection /></el-icon>
              <span>{{ data.label }}</span>
            </span>
          </template>
        </el-tree>
      </el-scrollbar>
    </el-aside>

    <el-container>
      <el-header class="workbench-header">
        <div>
          <el-breadcrumb separator="/">
            <el-breadcrumb-item>连接</el-breadcrumb-item>
            <el-breadcrumb-item>{{ schemaStore.currentDatabase || '未选择数据库' }}</el-breadcrumb-item>
            <el-breadcrumb-item v-if="schemaStore.currentTable">{{ schemaStore.currentTable }}</el-breadcrumb-item>
          </el-breadcrumb>
          <p>{{ connection?.host }}:{{ connection?.port }} · {{ connection?.username }}</p>
        </div>
        <el-button :icon="SwitchButton" @click="logout">断开连接</el-button>
      </el-header>

      <el-main class="workbench-main">
        <div class="metric-strip">
          <el-card shadow="never">
            <span>数据库</span>
            <strong>{{ schemaStore.databases.length }}</strong>
          </el-card>
          <el-card shadow="never">
            <span>当前表数量</span>
            <strong>{{ schemaStore.tables.length }}</strong>
          </el-card>
          <el-card shadow="never">
            <span>当前对象</span>
            <strong>{{ schemaStore.currentTable || schemaStore.currentDatabase || '-' }}</strong>
          </el-card>
        </div>

        <el-empty v-if="!schemaStore.currentDatabase" description="请选择左侧数据库，或新建一个数据库" />

        <template v-else>
          <el-card class="workspace-card" shadow="never">
            <template #header>
              <div class="card-header">
                <div>
                  <h2>{{ schemaStore.currentDatabase }}</h2>
                  <span>数据库配置与数据表管理</span>
                </div>
                <div class="toolbar-line">
                  <el-button :icon="EditPen" @click="openDatabaseDialog('edit')">修改库配置</el-button>
                  <el-button type="danger" :icon="Delete" @click="removeDatabase">删除库</el-button>
                  <el-divider direction="vertical" />
                  <el-button type="primary" :icon="CirclePlus" @click="resetTableForm(); tableDialog = true">创建表</el-button>
                  <el-button type="danger" :icon="Delete" :disabled="!schemaStore.currentTable" @click="removeTable">删除表</el-button>
                </div>
              </div>
            </template>

            <el-table :data="schemaStore.tables" height="260" highlight-current-row @row-click="handleTableRowClick">
              <el-table-column prop="name" label="表名" min-width="180">
                <template #default="{ row }">
                  <el-link :type="row.name === schemaStore.currentTable ? 'primary' : 'default'" :underline="false">{{ row.name }}</el-link>
                </template>
              </el-table-column>
              <el-table-column prop="comment" label="备注" min-width="180" show-overflow-tooltip />
              <el-table-column prop="rowsCount" label="预估行数" width="110" />
              <el-table-column prop="createTime" label="创建时间" width="170" />
              <el-table-column prop="updateTime" label="更新时间" width="170" />
            </el-table>
          </el-card>

          <el-card class="workspace-card" shadow="never">
            <template #header>
              <div class="card-header">
                <div>
                  <h2>{{ schemaStore.currentTable || '表详情' }}</h2>
                  <span>{{ hasPrimaryKey ? `主键：${primaryKey}` : '无主键表仅支持查询与新增' }}</span>
                </div>
                <el-button-group>
                  <el-button :icon="Refresh" :disabled="!schemaStore.currentTable" :loading="loading" @click="refreshRows()">刷新数据</el-button>
                  <el-button type="primary" :icon="CirclePlus" :disabled="!schemaStore.currentTable" @click="openRowDialog('create')">新增行</el-button>
                </el-button-group>
              </div>
            </template>

            <el-empty v-if="!schemaStore.currentTable" description="请选择数据表查看结构和数据" />
            <el-tabs v-else v-model="activeTab">
              <el-tab-pane label="表结构" name="structure">
                <el-table :data="schemaStore.tableDetail?.columns || []" border>
                  <el-table-column prop="name" label="字段名" min-width="150" />
                  <el-table-column prop="columnType" label="字段类型" min-width="150" />
                  <el-table-column label="约束" min-width="170">
                    <template #default="{ row }">
                      <el-space wrap>
                        <el-tag v-if="row.primaryKey" size="small" type="primary">主键</el-tag>
                        <el-tag v-if="row.autoIncrement" size="small" type="success">自增</el-tag>
                        <el-tag v-if="!row.nullable" size="small" type="warning">非空</el-tag>
                      </el-space>
                    </template>
                  </el-table-column>
                  <el-table-column prop="defaultValue" label="默认值" min-width="130" show-overflow-tooltip />
                  <el-table-column prop="comment" label="备注" min-width="180" show-overflow-tooltip />
                </el-table>
              </el-tab-pane>

              <el-tab-pane label="表数据" name="data">
                <el-alert
                  v-if="schemaStore.currentTable && !hasPrimaryKey"
                  title="当前表没有主键，行级修改和删除已禁用。"
                  type="warning"
                  show-icon
                  :closable="false"
                  class="data-alert"
                />
                <el-table :data="schemaStore.rows.records" border height="420" empty-text="暂无数据">
                  <el-table-column
                    v-for="column in schemaStore.tableDetail?.columns || []"
                    :key="column.name"
                    :prop="column.name"
                    :label="column.name"
                    min-width="150"
                    show-overflow-tooltip
                  />
                  <el-table-column label="操作" fixed="right" width="132">
                    <template #default="{ row }">
                      <el-button link type="primary" :disabled="!hasPrimaryKey" @click="openRowDialog('edit', row)">编辑</el-button>
                      <el-button link type="danger" :disabled="!hasPrimaryKey" @click="removeRow(row)">删除</el-button>
                    </template>
                  </el-table-column>
                </el-table>
                <div class="pagination-line">
                  <el-pagination
                    background
                    layout="total, prev, pager, next"
                    :total="schemaStore.rows.total"
                    :page-size="schemaStore.rows.pageSize"
                    :current-page="schemaStore.rows.page"
                    @current-change="refreshRows"
                  />
                </div>
              </el-tab-pane>
            </el-tabs>
          </el-card>
        </template>
      </el-main>
    </el-container>

    <el-dialog v-model="databaseDialog" :title="databaseDialogMode === 'create' ? '新建数据库' : '修改数据库配置'" width="460px">
      <el-form label-position="top">
        <el-form-item label="数据库名">
          <el-input v-model.trim="databaseForm.databaseName" :disabled="databaseDialogMode === 'edit'" />
        </el-form-item>
        <el-form-item label="字符集">
          <el-select v-model="databaseForm.charset">
            <el-option label="utf8mb4" value="utf8mb4" />
            <el-option label="utf8" value="utf8" />
          </el-select>
        </el-form-item>
        <el-form-item label="排序规则">
          <el-select v-model="databaseForm.collation">
            <el-option v-if="databaseForm.charset === 'utf8mb4'" label="utf8mb4_general_ci" value="utf8mb4_general_ci" />
            <el-option v-if="databaseForm.charset === 'utf8mb4'" label="utf8mb4_unicode_ci" value="utf8mb4_unicode_ci" />
            <el-option v-if="databaseForm.charset === 'utf8mb4'" label="utf8mb4_0900_ai_ci" value="utf8mb4_0900_ai_ci" />
            <el-option v-if="databaseForm.charset === 'utf8'" label="utf8_general_ci" value="utf8_general_ci" />
            <el-option v-if="databaseForm.charset === 'utf8'" label="utf8_unicode_ci" value="utf8_unicode_ci" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="databaseDialog = false">取消</el-button>
        <el-button type="primary" :loading="loading" @click="submitDatabase">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="tableDialog" title="创建数据表" width="1120px" top="5vh">
      <el-form label-position="top">
        <div class="dialog-grid">
          <el-form-item label="表名">
            <el-input v-model.trim="tableForm.tableName" />
          </el-form-item>
          <el-form-item label="表备注">
            <el-input v-model.trim="tableForm.comment" />
          </el-form-item>
        </div>
      </el-form>
      <div class="designer-toolbar">
        <strong>字段设计</strong>
        <el-button :icon="CirclePlus" @click="addColumn">添加字段</el-button>
      </div>
      <el-table :data="tableForm.columns" border max-height="420">
        <el-table-column label="字段名" min-width="140">
          <template #default="{ row }"><el-input v-model.trim="row.name" /></template>
        </el-table-column>
        <el-table-column label="类型" width="130">
          <template #default="{ row }">
            <el-select v-model="row.dataType">
              <el-option v-for="type in typeOptions" :key="type" :label="type" :value="type" />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="长度" width="110">
          <template #default="{ row }"><el-input-number v-model="row.length" :min="1" controls-position="right" /></template>
        </el-table-column>
        <el-table-column label="精度" width="110">
          <template #default="{ row }"><el-input-number v-model="row.precision" :min="1" controls-position="right" /></template>
        </el-table-column>
        <el-table-column label="小数" width="110">
          <template #default="{ row }"><el-input-number v-model="row.scale" :min="0" controls-position="right" /></template>
        </el-table-column>
        <el-table-column label="主键" width="76" align="center">
          <template #default="{ row }"><el-checkbox v-model="row.primaryKey" /></template>
        </el-table-column>
        <el-table-column label="自增" width="76" align="center">
          <template #default="{ row }"><el-checkbox v-model="row.autoIncrement" /></template>
        </el-table-column>
        <el-table-column label="可空" width="76" align="center">
          <template #default="{ row }"><el-checkbox v-model="row.nullable" /></template>
        </el-table-column>
        <el-table-column label="默认值" min-width="130">
          <template #default="{ row }"><el-input v-model.trim="row.defaultValue" /></template>
        </el-table-column>
        <el-table-column label="备注" min-width="150">
          <template #default="{ row }"><el-input v-model.trim="row.comment" /></template>
        </el-table-column>
        <el-table-column label="操作" fixed="right" width="84">
          <template #default="{ $index }">
            <el-button link type="danger" :disabled="tableForm.columns.length <= 1" @click="removeColumn($index)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <template #footer>
        <el-button @click="tableDialog = false">取消</el-button>
        <el-button type="primary" :loading="loading" @click="submitTable">创建</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="rowDialog" :title="rowDialogMode === 'create' ? '新增行数据' : '编辑行数据'" width="560px">
      <el-form label-position="top">
        <el-form-item
          v-for="column in schemaStore.tableDetail?.columns || []"
          v-show="!(rowDialogMode === 'create' && column.autoIncrement)"
          :key="column.name"
          :label="`${column.name} · ${column.columnType}`"
        >
          <el-input v-model="rowForm[column.name]" :disabled="rowDialogMode === 'edit' && column.primaryKey" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="rowDialog = false">取消</el-button>
        <el-button type="primary" :loading="loading" @click="submitRow">保存</el-button>
      </template>
    </el-dialog>
  </el-container>
</template>
