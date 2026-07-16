<script setup lang="ts">
import { onMounted, ref, watch } from 'vue';
import * as monaco from 'monaco-editor';
import EditorWorker from 'monaco-editor/esm/vs/editor/editor.worker?worker';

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

(self as unknown as { MonacoEnvironment?: monaco.Environment }).MonacoEnvironment = {
  getWorker() {
    return new EditorWorker() as Worker;
  },
};

onMounted(() => {
  if (!editorContainer.value) return;

  editor = monaco.editor.create(editorContainer.value, {
    value: props.modelValue,
    language: 'sql',
    theme: 'vs',
    fontSize: 14,
    fontFamily: "'JetBrains Mono', 'Fira Code', Consolas, monospace",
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
      showFunctions: true,
    },
  });

  editor.onDidChangeModelContent(() => {
    emit('update:modelValue', editor!.getValue());
  });

  editor.addCommand(monaco.KeyMod.CtrlCmd | monaco.KeyCode.Enter, () => {
    const sql = getExecutableSql();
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

function getSelectedSql() {
  if (!editor) return '';
  const selection = editor.getSelection();
  const model = editor.getModel();
  if (!selection || !model || selection.isEmpty()) return '';
  return model.getValueInRange(selection).trim();
}

function isGoLine(line: string) {
  return /^\s*GO\s*;?\s*$/i.test(line);
}

function findCurrentStatement() {
  if (!editor) return '';
  const model = editor.getModel();
  const position = editor.getPosition();
  if (!model || !position) return '';

  const lineCount = model.getLineCount();
  let startLine = 1;
  let endLine = lineCount;

  for (let line = position.lineNumber - 1; line >= 1; line--) {
    const text = model.getLineContent(line);
    if (isGoLine(text) || text.trim().endsWith(';')) {
      startLine = line + 1;
      break;
    }
  }

  for (let line = position.lineNumber + 1; line <= lineCount; line++) {
    const text = model.getLineContent(line);
    if (isGoLine(text)) {
      endLine = line - 1;
      break;
    }
    if (text.trim().endsWith(';')) {
      endLine = line;
      break;
    }
  }

  return model.getValueInRange({
    startLineNumber: startLine,
    startColumn: 1,
    endLineNumber: endLine,
    endColumn: model.getLineMaxColumn(endLine),
  }).replace(/^\s*GO\s*;?\s*$/gim, '').trim();
}

function getExecutableSql() {
  const selectedSql = getSelectedSql();
  return selectedSql || findCurrentStatement() || editor?.getValue().trim() || '';
}

defineExpose({
  getExecutableSql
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
