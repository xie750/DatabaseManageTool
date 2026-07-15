<script setup lang="ts">
import { reactive, watch } from 'vue';
import { Plus, Trash2 } from 'lucide-vue-next';
import type { ColumnDefinition, CreateTableRequest } from '../../types/table';

const props = defineProps<{ open: boolean }>();
const emit = defineEmits<{
  close: [];
  submit: [payload: CreateTableRequest];
}>();

const typeOptions = ['int', 'bigint', 'decimal', 'double', 'varchar', 'char', 'text', 'longtext', 'date', 'datetime', 'timestamp', 'time', 'boolean'];

const form = reactive<CreateTableRequest>({
  tableName: '',
  comment: '',
  columns: []
});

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

function addColumn() {
  form.columns.push(newColumn());
}

function removeColumn(index: number) {
  if (form.columns.length > 1) {
    form.columns.splice(index, 1);
  }
}

watch(() => props.open, (open) => {
  if (open) {
    form.tableName = '';
    form.comment = '';
    form.columns = [newColumn()];
  }
});
</script>

<template>
  <div v-if="open" class="modal-backdrop">
    <form class="modal wide" @submit.prevent="emit('submit', JSON.parse(JSON.stringify(form)))">
      <h2>创建数据表</h2>
      <div class="two-fields">
        <label>
          表名
          <input v-model.trim="form.tableName" required />
        </label>
        <label>
          表备注
          <input v-model.trim="form.comment" />
        </label>
      </div>
      <div class="designer-head">
        <strong>字段</strong>
        <button type="button" @click="addColumn">
          <Plus :size="16" />
          添加字段
        </button>
      </div>
      <div class="columns-editor">
        <div v-for="(column, index) in form.columns" :key="index" class="column-line">
          <input v-model.trim="column.name" placeholder="字段名" required />
          <select v-model="column.dataType">
            <option v-for="type in typeOptions" :key="type" :value="type">{{ type }}</option>
          </select>
          <input v-model.number="column.length" type="number" min="1" placeholder="长度" />
          <label class="check"><input v-model="column.primaryKey" type="checkbox" /> 主键</label>
          <label class="check"><input v-model="column.autoIncrement" type="checkbox" /> 自增</label>
          <label class="check"><input v-model="column.nullable" type="checkbox" /> 可空</label>
          <input v-model.trim="column.defaultValue" placeholder="默认值" />
          <input v-model.trim="column.comment" placeholder="备注" />
          <button class="icon-button danger" type="button" title="删除字段" :disabled="form.columns.length <= 1" @click="removeColumn(index)">
            <Trash2 :size="16" />
          </button>
        </div>
      </div>
      <div class="modal-actions">
        <button type="button" @click="emit('close')">取消</button>
        <button class="primary" type="submit">创建</button>
      </div>
    </form>
  </div>
</template>
