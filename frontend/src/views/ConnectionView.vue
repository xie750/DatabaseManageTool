<script setup lang="ts">
import { reactive, ref } from 'vue';
import { useRouter } from 'vue-router';
import {
  Activity,
  ArrowRight,
  BadgeCheck,
  Database,
  KeyRound,
  Link2,
  LockKeyhole,
  PlugZap,
  Server,
  ShieldCheck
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

const form = reactive<ConnectionRequest>({
  dbType: 'MYSQL',
  host: '127.0.0.1',
  port: 3306,
  username: 'root',
  password: ''
});

let toastTimer: number | undefined;

function showToast(kind: ToastKind, title: string, message = '') {
  toast.show = true;
  toast.kind = kind;
  toast.title = title;
  toast.message = message;
  window.clearTimeout(toastTimer);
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
    <div class="mx-auto grid min-h-[calc(100dvh-48px)] max-w-7xl items-center gap-6 xl:grid-cols-[minmax(0,1fr)_minmax(420px,460px)]">
      <section class="grid min-w-0 gap-8">
        <div class="flex min-w-0 items-center gap-3">
          <div class="grid h-11 w-11 place-items-center rounded-lg border border-teal-200 bg-white text-teal-700 shadow-sm">
            <Database :size="22" />
          </div>
          <div class="min-w-0">
            <p class="text-sm font-semibold text-teal-700">Web MySQL Console</p>
            <p class="truncate text-xs text-slate-500">Database administration workspace</p>
          </div>
        </div>

        <div class="max-w-3xl min-w-0">
          <div class="mb-4 inline-flex max-w-full items-center gap-2 rounded-full border border-slate-200 bg-white px-3 py-1 text-xs font-semibold text-slate-600 shadow-sm">
            <Activity :size="14" />
            面向开发和运维的轻量级 MySQL 工作台
          </div>
          <h1 class="max-w-[20ch] text-3xl font-semibold leading-tight tracking-normal text-slate-950 sm:text-4xl xl:text-5xl">
            连接实例后，直接管理库、表结构和行数据。
          </h1>
          <p class="mt-5 max-w-2xl text-base leading-8 text-slate-600">
            保持工具界面的低噪声和高密度：左侧浏览数据库对象，中间处理结构和数据，危险操作统一二次确认。
          </p>
        </div>

        <div class="grid max-w-3xl min-w-0 gap-3 md:grid-cols-3">
          <div class="ui-panel min-w-0 p-4">
            <Server class="mb-3 text-teal-700" :size="21" />
            <h2 class="font-semibold text-slate-950">实例级浏览</h2>
            <p class="mt-2 text-sm leading-6 text-slate-500">连接后统一加载数据库和表对象。</p>
          </div>
          <div class="ui-panel min-w-0 p-4">
            <BadgeCheck class="mb-3 text-emerald-700" :size="21" />
            <h2 class="font-semibold text-slate-950">结构化编辑</h2>
            <p class="mt-2 text-sm leading-6 text-slate-500">建库、建表、字段约束集中处理。</p>
          </div>
          <div class="ui-panel min-w-0 p-4">
            <ShieldCheck class="mb-3 text-amber-700" :size="21" />
            <h2 class="font-semibold text-slate-950">高危保护</h2>
            <p class="mt-2 text-sm leading-6 text-slate-500">删除和修改类操作保留确认路径。</p>
          </div>
        </div>
      </section>

      <section class="ui-card min-w-0 p-5 sm:p-6">
        <div class="mb-6 flex flex-wrap items-start justify-between gap-4">
          <div class="min-w-0">
            <h2 class="text-xl font-semibold text-slate-950">连接 MySQL</h2>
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
      class="app-toast"
      :class="{
        'border-emerald-200': toast.kind === 'success',
        'border-red-200': toast.kind === 'error'
      }"
      role="status"
      aria-live="polite"
    >
      <p class="font-semibold text-slate-950">{{ toast.title }}</p>
      <p v-if="toast.message" class="mt-1 text-sm text-slate-600">{{ toast.message }}</p>
    </div>
  </main>
</template>
