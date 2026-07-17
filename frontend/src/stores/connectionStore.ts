import { reactive } from 'vue';
import type { ConnectionVO } from '../types/connection';
import { resetSchemaState } from './schemaStore';

const saved = sessionStorage.getItem('webmysql.connection');

export const connectionStore = reactive<{
  connection: ConnectionVO | null;
}>({
  connection: saved ? JSON.parse(saved) as ConnectionVO : null
});

export function setConnection(connection: ConnectionVO | null) {
  const previousId = connectionStore.connection?.connectionId;
  const nextId = connection?.connectionId;
  if (previousId !== nextId) {
    resetSchemaState();
  }
  connectionStore.connection = connection;
  if (connection) {
    sessionStorage.setItem('webmysql.connection', JSON.stringify(connection));
  } else {
    sessionStorage.removeItem('webmysql.connection');
  }
}
