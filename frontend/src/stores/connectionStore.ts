import { reactive } from 'vue';
import type { ConnectionVO } from '../types/connection';

const saved = sessionStorage.getItem('webmysql.connection');

export const connectionStore = reactive<{
  connection: ConnectionVO | null;
}>({
  connection: saved ? JSON.parse(saved) as ConnectionVO : null
});

export function setConnection(connection: ConnectionVO | null) {
  connectionStore.connection = connection;
  if (connection) {
    sessionStorage.setItem('webmysql.connection', JSON.stringify(connection));
  } else {
    sessionStorage.removeItem('webmysql.connection');
  }
}
