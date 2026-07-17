import { pathSegment, request, unwrap } from './request';
import type { ErModelVO } from '../types/er';

export function getErModel(connectionId: string, databaseName: string) {
  return unwrap<ErModelVO>(request.get(`/connections/${pathSegment(connectionId)}/databases/${pathSegment(databaseName)}/er-model`));
}
