import { request, unwrap } from './request';
import type { ErModelVO } from '../types/er';

export function getErModel(connectionId: string, databaseName: string) {
  return unwrap<ErModelVO>(request.get(`/connections/${connectionId}/databases/${databaseName}/er-model`));
}
