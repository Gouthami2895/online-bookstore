import { request } from './apiClient.js';
import { API_ENDPOINTS } from '../constants/apiEndpoints.js';

export const bookApi = {
  list(page, size, search, signal) {
    const query = new URLSearchParams({ page, size });
    if (search.trim()) query.set('search', search.trim());
    return request(`${API_ENDPOINTS.books}?${query}`, { signal });
  },
};
