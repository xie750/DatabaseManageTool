<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue';
import {
  Columns3,
  Database,
  KeyRound,
  Link2,
  Maximize2,
  RefreshCcw,
  Search,
  Table2,
  ZoomIn,
  ZoomOut
} from 'lucide-vue-next';
import { getErModel } from '../../api/er';
import type { ErColumnVO, ErModelVO, ErRelationVO, ErTableVO } from '../../types/er';

const props = defineProps<{
  connectionId: string;
  databaseName: string;
  selectedTable?: string;
}>();

const emit = defineEmits<{
  (event: 'select-table', tableName: string): void;
  (event: 'open-table', tableName: string): void;
}>();

type NodeLayout = {
  x: number;
  y: number;
  width: number;
  height: number;
};

const model = ref<ErModelVO | null>(null);
const loading = ref(false);
const errorMessage = ref('');
const searchText = ref('');
const zoom = ref(1);
const collapsedTables = reactive<Record<string, boolean>>({});
const layouts = reactive<Record<string, NodeLayout>>({});

const NODE_WIDTH = 286;
const HEADER_HEIGHT = 46;
const ROW_HEIGHT = 30;
const COLLAPSED_HEIGHT = 76;
const GAP_X = 86;
const GAP_Y = 54;

const filteredTables = computed(() => {
  const keyword = searchText.value.trim().toLowerCase();
  const tables = model.value?.tables || [];
  if (!keyword) return tables;
  return tables.filter((table) => {
    const tableMatched = table.name.toLowerCase().includes(keyword) || (table.comment || '').toLowerCase().includes(keyword);
    const columnMatched = table.columns.some((column) => column.name.toLowerCase().includes(keyword) || (column.comment || '').toLowerCase().includes(keyword));
    return tableMatched || columnMatched;
  });
});

const visibleTableNames = computed(() => new Set(filteredTables.value.map((table) => table.name)));

const visibleRelations = computed(() => (model.value?.relations || []).filter((relation) => (
  visibleTableNames.value.has(relation.sourceTable) && visibleTableNames.value.has(relation.targetTable)
)));

const canvasSize = computed(() => {
  let width = 720;
  let height = 420;
  for (const table of filteredTables.value) {
    const layout = getLayout(table);
    width = Math.max(width, layout.x + layout.width + 80);
    height = Math.max(height, layout.y + layout.height + 80);
  }
  return { width, height };
});

const relationLines = computed(() => visibleRelations.value.map((relation) => buildRelationLine(relation)).filter(Boolean) as Array<{
  id: string;
  name: string;
  path: string;
  labelX: number;
  labelY: number;
  physical: boolean;
}>);

async function loadModel() {
  if (!props.connectionId || !props.databaseName) return;
  loading.value = true;
  errorMessage.value = '';
  try {
    const data = await getErModel(props.connectionId, props.databaseName);
    model.value = data;
    initializeLayout(data.tables);
  } catch (error) {
    errorMessage.value = (error as Error).message || 'ER 图加载失败';
  } finally {
    loading.value = false;
  }
}

function initializeLayout(tables: ErTableVO[]) {
  const columnCount = Math.max(1, Math.ceil(Math.sqrt(tables.length * 1.4)));
  const rowHeights = tables.reduce<number[]>((heights, table, index) => {
    const row = Math.floor(index / columnCount);
    heights[row] = Math.max(heights[row] || 0, calculateNodeHeight(table));
    return heights;
  }, []);
  const rowOffsets = rowHeights.reduce<number[]>((offsets, height, row) => {
    offsets[row] = row === 0 ? 34 : offsets[row - 1] + rowHeights[row - 1] + GAP_Y;
    return offsets;
  }, []);

  tables.forEach((table, index) => {
    collapsedTables[table.name] = collapsedTables[table.name] ?? Boolean(table.collapsed);
    const col = index % columnCount;
    const row = Math.floor(index / columnCount);
    layouts[table.name] = {
      x: 36 + col * (NODE_WIDTH + GAP_X),
      y: rowOffsets[row],
      width: NODE_WIDTH,
      height: calculateNodeHeight(table)
    };
  });
}

function calculateNodeHeight(table: ErTableVO) {
  if (collapsedTables[table.name]) return COLLAPSED_HEIGHT;
  return HEADER_HEIGHT + Math.max(table.columns.length, 1) * ROW_HEIGHT;
}

function getLayout(table: ErTableVO) {
  const layout = layouts[table.name];
  const height = calculateNodeHeight(table);
  if (!layout) {
    return { x: 36, y: 34, width: NODE_WIDTH, height };
  }
  layout.height = height;
  return layout;
}

function columnOffset(table: ErTableVO, columnName: string) {
  if (collapsedTables[table.name]) return COLLAPSED_HEIGHT / 2;
  const columnIndex = Math.max(0, table.columns.findIndex((column) => column.name === columnName));
  return HEADER_HEIGHT + columnIndex * ROW_HEIGHT + ROW_HEIGHT / 2;
}

function buildRelationLine(relation: ErRelationVO) {
  const sourceTable = model.value?.tables.find((table) => table.name === relation.sourceTable);
  const targetTable = model.value?.tables.find((table) => table.name === relation.targetTable);
  if (!sourceTable || !targetTable) return null;

  const sourceLayout = getLayout(sourceTable);
  const targetLayout = getLayout(targetTable);
  const sourceOnLeft = sourceLayout.x + sourceLayout.width <= targetLayout.x;
  const sourceX = sourceOnLeft ? sourceLayout.x + sourceLayout.width : sourceLayout.x;
  const targetX = sourceOnLeft ? targetLayout.x : targetLayout.x + targetLayout.width;
  const sourceY = sourceLayout.y + columnOffset(sourceTable, relation.sourceColumn);
  const targetY = targetLayout.y + columnOffset(targetTable, relation.targetColumn);
  const middleX = sourceOnLeft
    ? sourceX + Math.max(36, (targetX - sourceX) / 2)
    : sourceX - Math.max(36, (sourceX - targetX) / 2);

  return {
    id: relation.id,
    name: relation.name,
    path: `M ${sourceX} ${sourceY} L ${middleX} ${sourceY} L ${middleX} ${targetY} L ${targetX} ${targetY}`,
    labelX: middleX,
    labelY: (sourceY + targetY) / 2 - 6,
    physical: relation.relationType === 'PHYSICAL'
  };
}

function selectTable(tableName: string) {
  emit('select-table', tableName);
}

function toggleCollapsed(tableName: string) {
  collapsedTables[tableName] = !collapsedTables[tableName];
}

function resetLayout() {
  if (model.value) initializeLayout(model.value.tables);
}

function fitZoom() {
  zoom.value = 1;
}

function zoomIn() {
  zoom.value = Math.min(1.6, Number((zoom.value + 0.1).toFixed(2)));
}

function zoomOut() {
  zoom.value = Math.max(0.55, Number((zoom.value - 0.1).toFixed(2)));
}

let dragState: {
  tableName: string;
  startX: number;
  startY: number;
  originX: number;
  originY: number;
} | null = null;

function startDrag(event: PointerEvent, table: ErTableVO) {
  const target = event.target as HTMLElement;
  if (target.closest('button')) return;
  const layout = getLayout(table);
  dragState = {
    tableName: table.name,
    startX: event.clientX,
    startY: event.clientY,
    originX: layout.x,
    originY: layout.y
  };
  (event.currentTarget as HTMLElement).setPointerCapture(event.pointerId);
}

function dragNode(event: PointerEvent) {
  if (!dragState) return;
  const layout = layouts[dragState.tableName];
  if (!layout) return;
  layout.x = Math.max(12, dragState.originX + (event.clientX - dragState.startX) / zoom.value);
  layout.y = Math.max(12, dragState.originY + (event.clientY - dragState.startY) / zoom.value);
}

function stopDrag() {
  dragState = null;
}

function columnTitle(column: ErColumnVO) {
  return [column.comment, column.nullable ? 'NULL' : 'NOT NULL'].filter(Boolean).join(' · ');
}

watch(() => [props.connectionId, props.databaseName], () => {
  void loadModel();
});

onMounted(() => {
  void loadModel();
});
</script>

<template>
  <div class="er-diagram">
    <div class="er-toolbar">
      <div class="er-search">
        <Search :size="16" />
        <input v-model.trim="searchText" placeholder="搜索表或字段" />
      </div>
      <div class="er-toolbar-actions">
        <button class="ui-button ui-button-secondary" type="button" :disabled="loading" @click="loadModel">
          <RefreshCcw />
          刷新
        </button>
        <button class="ui-button ui-button-secondary" type="button" @click="resetLayout">
          <Maximize2 />
          自动排列
        </button>
        <button class="er-icon-button" type="button" title="缩小" aria-label="缩小" @click="zoomOut">
          <ZoomOut />
        </button>
        <button class="er-icon-button" type="button" title="重置缩放" aria-label="重置缩放" @click="fitZoom">
          {{ Math.round(zoom * 100) }}%
        </button>
        <button class="er-icon-button" type="button" title="放大" aria-label="放大" @click="zoomIn">
          <ZoomIn />
        </button>
      </div>
    </div>

    <div v-if="loading" class="er-state">
      <RefreshCcw class="er-spin" :size="22" />
      正在读取 ER 元数据
    </div>
    <div v-else-if="errorMessage" class="er-state er-state-error">
      {{ errorMessage }}
    </div>
    <div v-else-if="!filteredTables.length" class="er-state">
      <Database :size="24" />
      暂无可展示的表
    </div>
    <div v-else class="er-canvas-wrap">
      <div
        class="er-canvas"
        :style="{
          width: `${canvasSize.width}px`,
          height: `${canvasSize.height}px`,
          transform: `scale(${zoom})`
        }"
      >
        <svg class="er-relations" :width="canvasSize.width" :height="canvasSize.height" aria-hidden="true">
          <path
            v-for="line in relationLines"
            :key="line.id"
            :d="line.path"
            class="er-relation-line"
            :class="{ 'is-logical': !line.physical }"
          />
          <text
            v-for="line in relationLines"
            :key="`${line.id}-label`"
            class="er-relation-label"
            :x="line.labelX"
            :y="line.labelY"
            text-anchor="middle"
          >
            {{ line.name }}
          </text>
        </svg>

        <article
          v-for="table in filteredTables"
          :key="table.name"
          class="er-table-node"
          :class="{ 'is-selected': table.name === selectedTable }"
          :style="{
            width: `${getLayout(table).width}px`,
            height: `${getLayout(table).height}px`,
            transform: `translate(${getLayout(table).x}px, ${getLayout(table).y}px)`
          }"
          @click="selectTable(table.name)"
          @dblclick="emit('open-table', table.name)"
          @pointerdown="startDrag($event, table)"
          @pointermove="dragNode"
          @pointerup="stopDrag"
          @pointercancel="stopDrag"
        >
          <header class="er-table-header">
            <div class="min-w-0">
              <div class="er-table-title">
                <Table2 :size="16" />
                <span>{{ table.name }}</span>
              </div>
              <p>{{ table.comment || `${table.columns.length} 个字段` }}</p>
            </div>
            <button class="er-collapse-button" type="button" :aria-label="collapsedTables[table.name] ? '展开字段' : '折叠字段'" @click.stop="toggleCollapsed(table.name)">
              <Columns3 :size="15" />
            </button>
          </header>

          <div v-if="!collapsedTables[table.name]" class="er-column-list">
            <div v-for="column in table.columns" :key="column.id" class="er-column-row" :title="columnTitle(column)">
              <span class="er-column-flags">
                <KeyRound v-if="column.primaryKey" class="is-pk" :size="14" />
                <Link2 v-if="column.foreignKey" class="is-fk" :size="14" />
              </span>
              <span class="er-column-name">{{ column.name }}</span>
              <span class="er-column-type">{{ column.dataType }}</span>
              <span v-if="column.autoIncrement" class="er-column-mark">AI</span>
              <span v-else-if="!column.nullable" class="er-column-mark">N</span>
            </div>
          </div>
        </article>
      </div>
    </div>
  </div>
</template>

<style scoped>
.er-diagram {
  display: flex;
  min-height: 520px;
  flex-direction: column;
  background: #f8fafc;
}

.er-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  border-bottom: 1px solid var(--border);
  padding: 12px;
  background: #ffffff;
}

.er-search {
  display: flex;
  width: min(360px, 100%);
  min-height: 38px;
  align-items: center;
  gap: 8px;
  border: 1px solid var(--input);
  border-radius: 7px;
  padding: 0 10px;
  color: #64748b;
  background: #ffffff;
}

.er-search input {
  min-width: 0;
  flex: 1;
  border: 0;
  outline: 0;
  color: var(--foreground);
  background: transparent;
}

.er-toolbar-actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: 8px;
}

.er-icon-button {
  display: inline-grid;
  min-width: 38px;
  height: 38px;
  place-items: center;
  border: 1px solid var(--border);
  border-radius: 7px;
  color: #334155;
  background: #ffffff;
  font-size: 12px;
  font-weight: 700;
}

.er-icon-button:hover {
  background: #f1f5f9;
}

.er-icon-button svg {
  width: 16px;
  height: 16px;
}

.er-canvas-wrap {
  min-height: 0;
  flex: 1;
  overflow: auto;
  background:
    linear-gradient(#e2e8f0 1px, transparent 1px),
    linear-gradient(90deg, #e2e8f0 1px, transparent 1px),
    #f8fafc;
  background-size: 24px 24px;
}

.er-canvas {
  position: relative;
  transform-origin: top left;
}

.er-relations {
  position: absolute;
  inset: 0;
  overflow: visible;
  pointer-events: none;
}

.er-relation-line {
  fill: none;
  stroke: #0f766e;
  stroke-width: 1.7;
  stroke-linejoin: round;
  stroke-linecap: round;
}

.er-relation-line.is-logical {
  stroke: #64748b;
  stroke-dasharray: 6 5;
}

.er-relation-label {
  paint-order: stroke;
  stroke: #ffffff;
  stroke-width: 4px;
  fill: #0f766e;
  font-size: 11px;
  font-weight: 700;
}

.er-table-node {
  position: absolute;
  z-index: 1;
  overflow: hidden;
  border: 1px solid #cbd5e1;
  border-radius: 8px;
  background: #ffffff;
  box-shadow: 0 12px 30px rgba(15, 23, 42, 0.11);
  cursor: grab;
  user-select: none;
}

.er-table-node:active {
  cursor: grabbing;
}

.er-table-node.is-selected {
  border-color: #14b8a6;
  box-shadow:
    0 0 0 3px rgba(20, 184, 166, 0.18),
    0 14px 32px rgba(15, 23, 42, 0.14);
}

.er-table-header {
  display: flex;
  min-height: 46px;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  border-bottom: 1px solid var(--border);
  padding: 7px 10px;
  background: linear-gradient(180deg, #ffffff, #f8fafc);
}

.er-table-title {
  display: flex;
  min-width: 0;
  align-items: center;
  gap: 7px;
  color: #0f172a;
  font-weight: 760;
}

.er-table-title span,
.er-table-header p,
.er-column-name,
.er-column-type {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.er-table-title svg {
  flex: 0 0 auto;
  color: #0f766e;
}

.er-table-header p {
  margin-top: 1px;
  color: #64748b;
  font-size: 12px;
}

.er-collapse-button {
  display: grid;
  width: 30px;
  height: 30px;
  flex: 0 0 auto;
  place-items: center;
  border: 1px solid transparent;
  border-radius: 6px;
  color: #475569;
  background: transparent;
}

.er-collapse-button:hover {
  border-color: var(--border);
  background: #f1f5f9;
}

.er-column-list {
  background: #ffffff;
}

.er-column-row {
  display: grid;
  min-height: 30px;
  grid-template-columns: 36px minmax(0, 1fr) minmax(74px, 0.86fr) 30px;
  align-items: center;
  gap: 6px;
  border-bottom: 1px solid #eef2f7;
  padding: 0 10px;
  color: #334155;
  font-size: 12px;
}

.er-column-row:last-child {
  border-bottom: 0;
}

.er-column-flags {
  display: inline-flex;
  align-items: center;
  gap: 3px;
}

.er-column-flags svg {
  flex: 0 0 auto;
}

.er-column-flags .is-pk {
  color: #b45309;
}

.er-column-flags .is-fk {
  color: #0f766e;
}

.er-column-name {
  color: #0f172a;
  font-weight: 650;
}

.er-column-type {
  color: #64748b;
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 11px;
}

.er-column-mark {
  display: inline-grid;
  width: 24px;
  height: 20px;
  place-items: center;
  border-radius: 5px;
  color: #0f766e;
  background: #ccfbf1;
  font-size: 10px;
  font-weight: 800;
}

.er-state {
  display: grid;
  min-height: 420px;
  place-items: center;
  align-content: center;
  gap: 10px;
  color: #64748b;
  text-align: center;
}

.er-state-error {
  color: #dc2626;
}

.er-spin {
  animation: er-spin 0.9s linear infinite;
}

@keyframes er-spin {
  to {
    transform: rotate(360deg);
  }
}

@media (max-width: 860px) {
  .er-toolbar {
    align-items: stretch;
    flex-direction: column;
  }

  .er-toolbar-actions {
    justify-content: flex-start;
  }
}
</style>
