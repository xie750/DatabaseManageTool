<script setup lang="ts">
import { reactive, ref } from 'vue';
import { useRouter } from 'vue-router';
import { DatabaseZap, PlugZap } from 'lucide-vue-next';
import { createConnection, testConnection } from '../api/connection';
import { setConnection } from '../stores/connectionStore';
import type { ConnectionRequest } from '../types/connection';

const router = useRouter();
const loading = ref(false);
const message = ref('');
const form = reactive<ConnectionRequest>({
  dbType: 'MYSQL',
  host: '127.0.0.1',
  port: 3306,
  username: 'root',
  password: ''
});

async function runTest() {
  loading.value = true;
  message.value = '';
  try {
    await testConnection(form);
    message.value = '连接测试成功';
  } catch (error) {
    message.value = (error as Error).message;
  } finally {
    loading.value = false;
  }
}

async function connect() {
  loading.value = true;
  message.value = '';
  try {
    const connection = await createConnection(form);
    setConnection(connection);
    await router.push('/workspace');
  } catch (error) {
    message.value = (error as Error).message;
  } finally {
    loading.value = false;
  }
}
</script>

<template>
  <main class="connection-page">
    <form class="connection-form" @submit.prevent="connect">
      <div class="brand-line">
        <DatabaseZap :size="32" />
        <h1>Web MySQL</h1>
      </div>
      <label>
        数据库类型
        <select v-model="form.dbType">
          <option value="MYSQL">MYSQL</option>
        </select>
      </label>
      <div class="two-fields">
        <label>
          Host
          <input v-model.trim="form.host" required />
        </label>
        <label>
          Port
          <input v-model.number="form.port" type="number" required min="1" />
        </label>
      </div>
      <label>
        Username
        <input v-model.trim="form.username" required />
      </label>
      <label>
        Password
        <input v-model="form.password" type="password" />
      </label>
      <div class="form-actions">
        <button type="button" :disabled="loading" @click="runTest">
          <PlugZap :size="16" />
          测试连接
        </button>
        <button class="primary" type="submit" :disabled="loading">进入工作台</button>
      </div>
      <p v-if="message" class="notice">{{ message }}</p>
    </form>
  </main>
</template>
