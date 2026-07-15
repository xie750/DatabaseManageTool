<script setup lang="ts">
import { reactive, ref } from 'vue';
import { useRouter } from 'vue-router';
import { DataAnalysis, Link, Lock, Monitor, Promotion } from '@element-plus/icons-vue';
import { ElMessage } from 'element-plus';
import { createConnection, testConnection } from '../api/connection';
import { setConnection } from '../stores/connectionStore';
import type { ConnectionRequest } from '../types/connection';

const router = useRouter();
const loading = ref(false);
const lastStatus = ref<'idle' | 'success' | 'error'>('idle');
const form = reactive<ConnectionRequest>({
  dbType: 'MYSQL',
  host: '127.0.0.1',
  port: 3306,
  username: 'root',
  password: ''
});

async function runTest() {
  loading.value = true;
  lastStatus.value = 'idle';
  try {
    await testConnection(form);
    lastStatus.value = 'success';
    ElMessage.success('连接测试成功');
  } catch (error) {
    lastStatus.value = 'error';
    ElMessage.error((error as Error).message);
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
    ElMessage.success('连接成功，正在进入工作台');
    await router.push('/workspace');
  } catch (error) {
    lastStatus.value = 'error';
    ElMessage.error((error as Error).message);
  } finally {
    loading.value = false;
  }
}
</script>

<template>
  <main class="login-shell">
    <section class="login-intro">
      <div class="product-mark">
        <el-icon><DataAnalysis /></el-icon>
        <span>Web MySQL Console</span>
      </div>
      <h1>数据库可视化管理工作台</h1>
      <p>动态连接 MySQL 实例，集中管理数据库、数据表结构和表数据 CRUD 操作。</p>
      <div class="intro-grid">
        <div>
          <el-icon><Monitor /></el-icon>
          <strong>实例级管理</strong>
          <span>连接后浏览全部业务库和表结构。</span>
        </div>
        <div>
          <el-icon><Lock /></el-icon>
          <strong>安全校验</strong>
          <span>高危操作二次确认，动态标识符白名单过滤。</span>
        </div>
      </div>
    </section>

    <section class="login-panel">
      <div class="panel-titleline">
        <div>
          <h2>连接 MySQL</h2>
          <span>填写服务器连接参数</span>
        </div>
        <el-tag v-if="lastStatus === 'success'" type="success" effect="light">已通过测试</el-tag>
        <el-tag v-else-if="lastStatus === 'error'" type="danger" effect="light">连接异常</el-tag>
      </div>

      <el-form label-position="top" size="large" @submit.prevent>
        <el-form-item label="数据库类型">
          <el-select v-model="form.dbType">
            <el-option label="MySQL" value="MYSQL" />
          </el-select>
        </el-form-item>

        <div class="form-grid">
          <el-form-item label="Host">
            <el-input v-model.trim="form.host" placeholder="127.0.0.1" />
          </el-form-item>
          <el-form-item label="Port">
            <el-input-number v-model="form.port" :min="1" :max="65535" controls-position="right" />
          </el-form-item>
        </div>

        <el-form-item label="Username">
          <el-input v-model.trim="form.username" autocomplete="username" placeholder="root" />
        </el-form-item>

        <el-form-item label="Password">
          <el-input v-model="form.password" type="password" show-password autocomplete="current-password" />
        </el-form-item>

        <div class="login-actions">
          <el-button :icon="Link" :loading="loading" @click="runTest">测试连接</el-button>
          <el-button type="primary" :icon="Promotion" :loading="loading" @click="connect">进入工作台</el-button>
        </div>
      </el-form>
    </section>
  </main>
</template>
