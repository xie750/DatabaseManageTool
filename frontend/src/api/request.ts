import axios, { AxiosError } from 'axios';
import type { ApiResponse } from '../types/common';

export const request = axios.create({
  baseURL: '/api',
  timeout: 15000
});

request.interceptors.response.use(
  (response) => {
    const body = response.data as ApiResponse<unknown>;
    if (body && typeof body.code === 'number' && body.code !== 200) {
      return Promise.reject(new Error(body.message || '请求失败'));
    }
    return response;
  },
  (error: AxiosError<ApiResponse<unknown>>) => {
    const data = error.response?.data;
    const status = error.response?.status;
    const message = data && typeof data === 'object' && 'message' in data
      ? String(data.message)
      : status === 500
        ? '后端服务不可用，请确认 Spring Boot 已在 8080 端口启动'
        : error.message || '网络异常';
    return Promise.reject(new Error(message));
  }
);

export async function unwrap<T>(promise: Promise<{ data: ApiResponse<T> }>): Promise<T> {
  const response = await promise;
  return response.data.data;
}

export function pathSegment(value: string | number) {
  return encodeURIComponent(String(value));
}
