import { request } from './apiClient.js';
import { API_ENDPOINTS } from '../constants/apiEndpoints.js';
import { MIN_CART_QUANTITY } from '../constants/cart.js';

export const cartApi = {
  get: (signal) => request(API_ENDPOINTS.cart, { signal, authenticated: true }),
  addItem: (bookId, quantity = MIN_CART_QUANTITY) =>
    request(API_ENDPOINTS.cartItems, {
      method: 'POST',
      json: { bookId, quantity },
      authenticated: true,
    }),
  updateItem: (bookId, quantity) =>
    request(`${API_ENDPOINTS.cartItems}/${bookId}`, {
      method: 'PUT',
      json: { quantity },
      authenticated: true,
    }),
  removeItem: (bookId) =>
    request(`${API_ENDPOINTS.cartItems}/${bookId}`, { method: 'DELETE', authenticated: true }),
  clear: () => request(API_ENDPOINTS.cart, { method: 'DELETE', authenticated: true }),
};
