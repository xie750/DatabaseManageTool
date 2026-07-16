import { createRouter, createWebHistory } from 'vue-router';
import ConnectionView from '../views/ConnectionView.vue';
import WorkspaceView from '../views/WorkspaceView.vue';

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', name: 'connection', component: ConnectionView },
    { path: '/workspace', name: 'workspace', component: WorkspaceView },
    { path: '/sql', name: 'sql', redirect: { path: '/workspace', query: { panel: 'sql' } } }
  ]
});

export default router;
