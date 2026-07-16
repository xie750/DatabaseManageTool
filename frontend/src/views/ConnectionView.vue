<script setup lang="ts">
import { onMounted, onUnmounted, reactive, ref, watch } from 'vue';
import { useRouter } from 'vue-router';
import {
  Activity,
  ArrowRight,
  BadgeCheck,
  CheckCircle2,
  Database,
  Info,
  KeyRound,
  Link2,
  LockKeyhole,
  PlugZap,
  Server,
  ShieldCheck,
  X,
  XCircle
} from 'lucide-vue-next';
import { createConnection, testConnection } from '../api/connection';
import { setConnection } from '../stores/connectionStore';
import type { ConnectionRequest } from '../types/connection';

type ToastKind = 'success' | 'error' | 'info';

const router = useRouter();
const loading = ref(false);
const lastStatus = ref<'idle' | 'success' | 'error'>('idle');
const toast = reactive({
  show: false,
  kind: 'info' as ToastKind,
  title: '',
  message: ''
});
const toastKey = ref(0);

/* ========== 打字机效果（循环：打字 → 暂停 → 删除 → 暂停） ========== */
const FULL_TITLE = '连接实例后，直接管理库、表结构和行数据。';
const HIGHLIGHT_START = 10; // "库" 在全文中的索引
const HIGHLIGHT_END = 13;   // "表" 的结束索引（不含）
const typedText = ref('');
const isTyping = ref(true);
let typeTimer: number | null = null;
let phase: 'typing' | 'pause-full' | 'deleting' | 'pause-empty' = 'typing';

function resetTyping() {
  typedText.value = '';
  isTyping.value = true;
  phase = 'typing';
}

function tickTypewriter() {
  if (phase === 'typing') {
    if (typedText.value.length < FULL_TITLE.length) {
      typedText.value += FULL_TITLE[typedText.value.length];
    } else {
      phase = 'pause-full';
      typeTimer = window.setTimeout(tickTypewriter, 2200);
      return;
    }
  } else if (phase === 'pause-full') {
    phase = 'deleting';
    isTyping.value = false;
  } else if (phase === 'deleting') {
    if (typedText.value.length > 0) {
      typedText.value = typedText.value.slice(0, -1);
    } else {
      phase = 'pause-empty';
      typeTimer = window.setTimeout(() => {
        resetTyping();
        tickTypewriter();
      }, 600);
      return;
    }
  }
  const speed = phase === 'deleting' ? 45 : 85;
  typeTimer = window.setTimeout(tickTypewriter, speed);
}

onMounted(() => {
  tickTypewriter();
});

onUnmounted(() => {
  if (typeTimer) clearTimeout(typeTimer);
});

/* ========== Toast ========== */

const form = reactive<ConnectionRequest>({
  dbType: 'MYSQL',
  host: '127.0.0.1',
  port: 3306,
  username: 'root',
  password: ''
});

watch(() => form.dbType, (dbType) => {
  form.port = dbType === 'SQL_SERVER' ? 1433 : dbType === 'DM' ? 5236 : 3306;
});

let toastTimer: number | undefined;

function showToast(kind: ToastKind, title: string, message = '') {
  window.clearTimeout(toastTimer);
  toast.show = true;
  toast.kind = kind;
  toast.title = title;
  toast.message = message;
  toastKey.value++;
  toastTimer = window.setTimeout(() => {
    toast.show = false;
  }, 3600);
}

async function runTest() {
  loading.value = true;
  lastStatus.value = 'idle';
  try {
    await testConnection(form);
    lastStatus.value = 'success';
    showToast('success', '连接测试成功', `${form.host}:${form.port} 可以访问`);
  } catch (error) {
    lastStatus.value = 'error';
    showToast('error', '连接测试失败', (error as Error).message);
  } finally {
    loading.value = false;
  }
}

async function connect() {
  loading.value = true;
  lastStatus.value = 'idle';
  try {
    const connection = await createConnection(form);
    setConnection(connection);
    showToast('success', '连接成功', '正在进入数据库工作台');
    await router.push('/workspace');
  } catch (error) {
    lastStatus.value = 'error';
    showToast('error', '连接失败', (error as Error).message);
  } finally {
    loading.value = false;
  }
}
</script>

<template>
  <main class="min-h-dvh overflow-x-hidden px-4 py-6 sm:px-6 lg:px-8">
    <div class="mx-auto grid min-h-[calc(100dvh-48px)] max-w-7xl content-center items-center gap-8 xl:grid-cols-[minmax(0,1fr)_minmax(420px,460px)]">
      <section class="min-w-0 xl:self-stretch">
        <div class="flex h-full min-w-0 flex-col">
          <div class="mb-9 flex min-w-0 items-center gap-3">
            <div class="grid h-11 w-11 shrink-0 place-items-center rounded-lg border border-teal-200 bg-white text-teal-700 shadow-sm">
              <Database :size="22" />
            </div>
            <div class="min-w-0">
              <p class="text-sm font-semibold text-teal-700">Web Database Console</p>
              <p class="truncate text-xs text-slate-500">Database administration workspace</p>
            </div>
          </div>

          <div class="mb-5 inline-flex w-full max-w-2xl self-start items-center gap-2 rounded-full border border-slate-200 bg-white/90 px-3 py-1 text-xs font-semibold text-slate-600 shadow-sm">
            <Activity :size="14" />
            面向开发和运维的轻量级数据库工作台
          </div>

          <h1 class="min-h-[156px] max-w-[18ch] text-4xl font-semibold leading-[1.12] text-slate-950 sm:text-[46px] xl:text-5xl">
            <span>{{ typedText.slice(0, Math.min(typedText.length, HIGHLIGHT_START)) }}</span>
            <span v-if="typedText.length > HIGHLIGHT_START" class="relative inline-block">
              <span class="relative z-10 text-teal-700">{{ typedText.slice(HIGHLIGHT_START, Math.min(typedText.length, HIGHLIGHT_END)) }}</span>
              <svg class="absolute -bottom-0.5 left-0 z-0 w-full" viewBox="0 0 200 12" fill="none" aria-hidden="true">
                <path d="M2 8 C50 2, 150 2, 198 8" stroke="#14b8a6" stroke-width="3" stroke-linecap="round" opacity="0.25" />
              </svg>
            </span>
            <span v-if="typedText.length > HIGHLIGHT_END">{{ typedText.slice(HIGHLIGHT_END) }}</span>
            <span v-if="isTyping" class="ml-0.5 inline-block h-[0.85em] w-[2px] -translate-y-[1px] bg-teal-700 align-middle" style="animation: blink 0.7s step-end infinite" />
          </h1>

          <p class="mt-6 max-w-xl text-base leading-7 text-slate-600">
            连接后直接进入数据库工作台，浏览对象、编辑结构、查看数据都在同一个清爽界面里完成。
          </p>

          <div class="mt-8 grid max-w-2xl min-w-0 gap-3 sm:grid-cols-3 xl:flex-1 xl:auto-rows-fr">
            <div class="flex min-h-[136px] min-w-0 flex-col items-start justify-center rounded-lg border border-slate-200 bg-white/75 p-4">
              <Server class="mb-3 shrink-0 text-teal-700" :size="22" />
              <div class="min-w-0">
                <h2 class="whitespace-nowrap text-base font-semibold text-slate-950">实例浏览</h2>
                <p class="mt-2 text-sm leading-6 text-slate-500">连接后统一加载数据库和表对象。</p>
              </div>
            </div>
            <div class="flex min-h-[136px] min-w-0 flex-col items-start justify-center rounded-lg border border-slate-200 bg-white/75 p-4">
              <BadgeCheck class="mb-3 shrink-0 text-emerald-700" :size="22" />
              <div class="min-w-0">
                <h2 class="whitespace-nowrap text-base font-semibold text-slate-950">结构编辑</h2>
                <p class="mt-2 text-sm leading-6 text-slate-500">建库、建表、字段约束集中处理。</p>
              </div>
            </div>
            <div class="flex min-h-[136px] min-w-0 flex-col items-start justify-center rounded-lg border border-slate-200 bg-white/75 p-4">
              <ShieldCheck class="mb-3 shrink-0 text-amber-700" :size="22" />
              <div class="min-w-0">
                <h2 class="whitespace-nowrap text-base font-semibold text-slate-950">高危保护</h2>
                <p class="mt-2 text-sm leading-6 text-slate-500">删除和修改类操作保留确认路径。</p>
              </div>
            </div>
          </div>
        </div>
      </section>

      <section class="ui-card min-w-0 p-5 sm:p-6">
        <div class="mb-6 flex flex-wrap items-start justify-between gap-4">
          <div class="min-w-0">
            <h2 class="text-xl font-semibold text-slate-950">连接数据库</h2>
            <p class="mt-1 text-sm text-slate-500">填写服务端连接参数</p>
          </div>
          <span
            v-if="lastStatus === 'success'"
            class="ui-badge ui-badge-primary"
          >
            <BadgeCheck :size="14" />
            已通过测试
          </span>
          <span
            v-else-if="lastStatus === 'error'"
            class="ui-badge ui-badge-danger"
          >
            连接异常
          </span>
        </div>

        <form class="grid gap-4" @submit.prevent="connect">
          <div>
            <label class="ui-label" for="db-type">数据库类型</label>
            <select id="db-type" v-model="form.dbType" class="ui-select">
              <option value="MYSQL">MySQL</option>
              <option value="SQL_SERVER">SQL Server</option>
              <option value="DM">达梦</option>
            </select>
          </div>

          <div class="grid gap-4 sm:grid-cols-[minmax(0,1fr)_132px]">
            <div>
              <label class="ui-label" for="host">Host</label>
              <div class="relative">
                <Server class="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" :size="16" />
                <input id="host" v-model.trim="form.host" class="ui-input input-with-icon" placeholder="127.0.0.1" autocomplete="off" />
              </div>
            </div>
            <div>
              <label class="ui-label" for="port">Port</label>
              <input id="port" v-model.number="form.port" class="ui-input" type="number" min="1" max="65535" />
            </div>
          </div>

          <div class="mt-4">
            <label class="ui-label" for="username">Username</label>
            <div class="relative">
              <KeyRound class="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" :size="16" />
              <input id="username" v-model.trim="form.username" class="ui-input input-with-icon" autocomplete="username" placeholder="root" />
            </div>
          </div>

          <div class="mt-4">
            <label class="ui-label" for="password">Password</label>
            <div class="relative">
              <LockKeyhole class="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" :size="16" />
              <input id="password" v-model="form.password" class="ui-input input-with-icon" type="password" autocomplete="current-password" />
            </div>
          </div>

          <div class="mt-2 grid gap-3 md:grid-cols-2">
            <button class="ui-button ui-button-secondary" type="button" :disabled="loading" @click="runTest">
              <Link2 />
              {{ loading ? '测试中...' : '测试连接' }}
            </button>
            <button class="ui-button ui-button-primary" type="submit" :disabled="loading">
              <PlugZap v-if="loading" />
              <ArrowRight v-else />
              {{ loading ? '连接中...' : '进入工作台' }}
            </button>
          </div>
        </form>
      </section>
    </div>

    <div
      v-if="toast.show"
      :key="toastKey"
      class="app-toast"
      :class="{
        'is-success': toast.kind === 'success',
        'is-error': toast.kind === 'error',
        'is-info': toast.kind === 'info'
      }"
      role="status"
      aria-live="polite"
    >
      <div class="app-toast-inner">
        <div class="app-toast-icon">
          <CheckCircle2 v-if="toast.kind === 'success'" />
          <XCircle v-else-if="toast.kind === 'error'" />
          <Info v-else />
        </div>
        <div class="app-toast-body">
          <p class="app-toast-title">{{ toast.title }}</p>
          <p v-if="toast.message" class="app-toast-message">{{ toast.message }}</p>
        </div>
        <button class="app-toast-close" type="button" @click="toast.show = false" aria-label="关闭通知">
          <X />
        </button>
      </div>
    </div>
  </main>
</template>
