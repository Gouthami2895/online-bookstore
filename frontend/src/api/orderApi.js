import { request } from './apiClient.js';
import { API_ENDPOINTS } from '../constants/apiEndpoints.js';

export const orderApi = {
  place: (attempt) =>
    request(API_ENDPOINTS.orders, {
      method: 'POST',
      json: attempt.body,
      headers: { 'Idempotency-Key': attempt.key },
      authenticated: true,
    }),
  list(page, size, signal) {
    const query = new URLSearchParams({ page, size });
    return request(`${API_ENDPOINTS.orders}?${query}`, { signal, authenticated: true });
  },
  get: (id, signal) => request(`${API_ENDPOINTS.orders}/${id}`, { signal, authenticated: true }),
  cancel: (id) =>
    request(`${API_ENDPOINTS.orders}/${id}/cancel`, { method: 'PATCH', authenticated: true }),
};
