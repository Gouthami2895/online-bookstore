import { request } from './apiClient.js';
import { API_ENDPOINTS } from '../constants/apiEndpoints.js';

export const authApi = {
  me: (signal) => request(API_ENDPOINTS.auth.me, { signal }),
  login: (email, password) =>
    request(API_ENDPOINTS.auth.login, { method: 'POST', form: { email, password } }),
  register: (data) => request(API_ENDPOINTS.auth.register, { method: 'POST', json: data }),
  logout: () => request(API_ENDPOINTS.auth.logout, { method: 'POST', authenticated: true }),
};
