// Only this module knows the backend URLs, authentication and CSRF details.
export class ApiError extends Error {
  constructor(status, message, validationErrors = {}) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.validationErrors = validationErrors;
  }
}

async function request(path, { method = 'GET', json, form, signal } = {}) {
  const headers = { Accept: 'application/json' };
  let body;

  if (json !== undefined) {
    headers['Content-Type'] = 'application/json';
    body = JSON.stringify(json);
  } else if (form !== undefined) {
    headers['Content-Type'] = 'application/x-www-form-urlencoded';
    body = new URLSearchParams(form);
  }

  // Fetch a fresh token before each write, including login/register.
  // Avoids retaining a stale token after Spring rotates it on login/logout.
  if (!['GET', 'HEAD', 'OPTIONS'].includes(method)) {
    const csrf = await request('/auth/csrf', { signal });
    if (!csrf?.headerName || !csrf?.token) {
      throw new Error('Could not obtain the security token.');
    }
    headers[csrf.headerName] = csrf.token;
  }

  let response;
  try {
    response = await fetch('/api' + path, {
      method, headers, body, signal, credentials: 'include',
    });
  } catch (error) {
    if (error.name === 'AbortError') throw error;
    throw new Error('Cannot reach the bookstore server. Check that Spring Boot is running.');
  }

  const raw = await response.text();
  let data;
  if (raw && response.headers.get('content-type')?.includes('json')) {
    try { data = JSON.parse(raw); } catch { /* handled below */ }
  }
  if (!response.ok) {
    throw new ApiError(response.status, data?.message || `Request failed (${response.status}).`, data?.validationErrors);
  }
  if (raw && data === undefined) {
    throw new Error('Unexpected server response. Check the API proxy.');
  }
  return data; // 200 login, 201 register and 204 cart/logout can have empty bodies.
}

export const api = {
  books: (signal) => request('/books', { signal }),
  me: (signal) => request('/auth/me', { signal }),
  register: (data) => request('/auth/register', { method: 'POST', json: data }),
  login: (email, password) => request('/auth/login', { method: 'POST', form: { email, password } }),
  logout: () => request('/auth/logout', { method: 'POST' }),
  cart: (signal) => request('/cart', { signal }),
  addItem: (bookId, quantity = 1) => request('/cart/items', { method: 'POST', json: { bookId, quantity } }),
  updateItem: (bookId, quantity) => request(`/cart/items/${bookId}`, { method: 'PUT', json: { quantity } }),
  removeItem: (bookId) => request(`/cart/items/${bookId}`, { method: 'DELETE' }),
  clearCart: () => request('/cart', { method: 'DELETE' }),
  placeOrder: () => request('/orders', { method: 'POST' }),
  orders: (signal) => request('/orders', { signal }),
  order: (id, signal) => request(`/orders/${id}`, { signal }),
  cancelOrder: (id) => request(`/orders/${id}/cancel`, { method: 'PATCH' }),
};
