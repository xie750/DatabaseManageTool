import { pathSegment, request, unwrap } from './request';
import type { ConnectionRequest, ConnectionVO } from '../types/connection';

export function testConnection(data: ConnectionRequest) {
  return unwrap<boolean>(request.post('/connections/test', data));
}

export function createConnection(data: ConnectionRequest) {
  return unwrap<ConnectionVO>(request.post('/connections', data));
}

export function closeConnection(connectionId: string) {
  return unwrap<void>(request.delete(`/connections/${pathSegment(connectionId)}`));
}
