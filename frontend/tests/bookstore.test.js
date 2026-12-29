import { afterEach, beforeEach, describe, expect, it, jest } from '@jest/globals';
import { authApi } from '../src/api/authApi.js';
import { ApiError, setUnauthorizedHandler } from '../src/api/apiClient.js';
import { bookApi } from '../src/api/bookApi.js';
import { cartApi } from '../src/api/cartApi.js';
import { orderApi } from '../src/api/orderApi.js';

function response(body, status = 200, contentType = 'application/json') {
  return {
    ok: status >= 200 && status < 300,
    status,
    text: jest.fn().mockResolvedValue(body),
    headers: { get: (name) => (name.toLowerCase() === 'content-type' ? contentType : null) },
  };
}

const json = (value, status = 200) => response(JSON.stringify(value), status);
const empty = (status) => response('', status);

function mockFetch(handler) {
  const calls = [];
  globalThis.fetch.mockImplementation(async (url, options) => {
    calls.push({ url, ...options });
    return handler(url, options);
  });
  return calls;
}

beforeEach(() => {
  globalThis.fetch = jest.fn();
  setUnauthorizedHandler(() => {});
});

afterEach(() => {
  setUnauthorizedHandler(() => {});
});

describe('API client contracts', () => {
  it('returns successful paginated responses and sends cookies without CSRF on GET', async () => {
    const page = {
      content: [{ id: 1 }],
      number: 1,
      size: 8,
      totalElements: 9,
      totalPages: 2,
      first: false,
      last: true,
      empty: false,
    };
    const calls = mockFetch((url) =>
      json(url.endsWith('/me') ? { email: 'reader@example.com' } : page),
    );

    await expect(bookApi.list(1, 8, '')).resolves.toEqual(page);
    await expect(authApi.me()).resolves.toEqual({ email: 'reader@example.com' });
    expect(calls.map((call) => call.url)).toEqual(['/api/books?page=1&size=8', '/api/auth/me']);
    expect(calls.every((call) => call.credentials === 'include' && call.method === 'GET')).toBe(
      true,
    );
    expect(calls.every((call) => !call.headers['X-CSRF-TOKEN'])).toBe(true);
  });

  it('encodes catalogue search and pagination parameters', async () => {
    const calls = mockFetch(() => json({ content: [], totalPages: 0 }));
    await bookApi.list(0, 8, 'C++ and Java');
    expect(calls[0].url).toBe('/api/books?page=0&size=8&search=C%2B%2B+and+Java');
  });

  it('sends registration as JSON and login as form data with a fresh CSRF token per write', async () => {
    let tokenNumber = 0;
    const calls = mockFetch((url) =>
      url.endsWith('/csrf')
        ? json({ token: `token-${++tokenNumber}`, headerName: 'X-CSRF-TOKEN' })
        : empty(url.endsWith('/register') ? 201 : 200),
    );
    const user = { name: 'Test User', email: 'reader@example.com', password: 'Password@123' };

    await authApi.register(user);
    await authApi.login(user.email, user.password);

    expect(calls[1].url).toBe('/api/auth/register');
    expect(JSON.parse(calls[1].body)).toEqual(user);
    expect(calls[1].headers['Content-Type']).toBe('application/json');
    expect(calls[1].headers['X-CSRF-TOKEN']).toBe('token-1');
    expect(calls[3].url).toBe('/api/auth/login');
    expect(calls[3].headers['Content-Type']).toBe('application/x-www-form-urlencoded');
    expect(calls[3].body.get('email')).toBe(user.email);
    expect(calls[3].body.get('password')).toBe(user.password);
    expect(calls[3].headers['X-CSRF-TOKEN']).toBe('token-2');
  });

  it('keeps cart and order endpoint methods, payloads, and checkout idempotency headers', async () => {
    const cart = {
      items: [{ bookId: 3, quantity: 2 }],
      totalQuantity: 2,
      totalPrice: 30,
      cartVersion: 'cart-version',
    };
    const calls = mockFetch((url, options) => {
      if (url.endsWith('/csrf')) return json({ token: 'csrf-token', headerName: 'X-CSRF-TOKEN' });
      if (options.method === 'GET') {
        return json(url.endsWith('/orders') ? { content: [{ id: 7 }] } : cart);
      }
      if (url.endsWith('/orders')) return json({ id: 7 }, 201);
      return empty(204);
    });

    await expect(cartApi.get()).resolves.toEqual(cart);
    await cartApi.addItem(3, 2);
    await cartApi.updateItem(3, 4);
    await cartApi.removeItem(3);
    await cartApi.clear();
    const attempt = {
      key: 'checkout-key',
      body: { paymentMethod: 'UPI', cartVersion: 'cart-version' },
    };
    await orderApi.place(attempt);
    await orderApi.list(0, 8);
    await orderApi.get(7);
    await orderApi.cancel(7);
    await authApi.logout();

    const writes = calls.filter((call) => !call.url.endsWith('/csrf'));
    expect(writes.map((call) => [call.method, call.url])).toEqual([
      ['GET', '/api/cart'],
      ['POST', '/api/cart/items'],
      ['PUT', '/api/cart/items/3'],
      ['DELETE', '/api/cart/items/3'],
      ['DELETE', '/api/cart'],
      ['POST', '/api/orders'],
      ['GET', '/api/orders?page=0&size=8'],
      ['GET', '/api/orders/7'],
      ['PATCH', '/api/orders/7/cancel'],
      ['POST', '/api/auth/logout'],
    ]);
    expect(JSON.parse(writes[1].body)).toEqual({ bookId: 3, quantity: 2 });
    expect(JSON.parse(writes[2].body)).toEqual({ quantity: 4 });
    expect(writes[5].headers['Idempotency-Key']).toBe(attempt.key);
    expect(JSON.parse(writes[5].body)).toEqual(attempt.body);
    expect(
      writes
        .filter((call) => call.method !== 'GET')
        .every((call) => call.headers['X-CSRF-TOKEN'] === 'csrf-token'),
    ).toBe(true);
  });

  it('preserves HTTP status, backend message, and validation errors', async () => {
    mockFetch((url) =>
      url.endsWith('/csrf')
        ? json({ token: 'token', headerName: 'X-CSRF-TOKEN' })
        : json(
            { message: 'Validation failed', validationErrors: { quantity: 'must be positive' } },
            400,
          ),
    );

    const addRequest = cartApi.addItem(1, 0);
    await expect(addRequest).rejects.toBeInstanceOf(ApiError);
    await expect(addRequest).rejects.toMatchObject({
      name: 'ApiError',
      status: 400,
      message: 'Validation failed',
      validationErrors: { quantity: 'must be positive' },
    });
  });

  it('reports network failures without retrying a mutation', async () => {
    globalThis.fetch.mockRejectedValue(new TypeError('offline'));
    await expect(bookApi.list(0, 8, '')).rejects.toThrow('Cannot reach the bookstore server');

    const calls = mockFetch(() => json({ message: 'Unavailable' }, 503));
    await expect(
      orderApi.place({ key: 'key', body: { paymentMethod: 'UPI', cartVersion: 'v1' } }),
    ).rejects.toMatchObject({ status: 503 });
    expect(calls).toHaveLength(1);
  });

  it('passes request cancellations through without converting them to network errors', async () => {
    const controller = new AbortController();
    const cancellation = new Error('request cancelled');
    cancellation.name = 'AbortError';
    globalThis.fetch.mockRejectedValue(cancellation);

    await expect(bookApi.list(0, 8, '', controller.signal)).rejects.toMatchObject({
      name: 'AbortError',
    });
  });

  it('rejects malformed JSON and unexpected successful response types', async () => {
    globalThis.fetch.mockResolvedValueOnce(response('{bad json'));
    await expect(bookApi.list(0, 8, '')).rejects.toThrow('Unexpected server response');

    globalThis.fetch.mockResolvedValueOnce(response('<html>proxy error</html>', 200, 'text/html'));
    await expect(bookApi.list(0, 8, '')).rejects.toThrow('Unexpected server response');
  });

  it('reports authenticated 401 responses centrally but leaves invalid login credentials local', async () => {
    const onExpired = jest.fn();
    setUnauthorizedHandler(onExpired);
    globalThis.fetch.mockResolvedValue(json({ message: 'Authentication required' }, 401));

    await expect(cartApi.get()).rejects.toMatchObject({ status: 401 });
    await expect(authApi.login('reader@example.com', 'wrong')).rejects.toMatchObject({
      status: 401,
    });
    expect(onExpired).toHaveBeenCalledTimes(1);
  });

  it('keeps a malformed authenticated 401 response as an HTTP error and expires the session', async () => {
    const onExpired = jest.fn();
    setUnauthorizedHandler(onExpired);
    globalThis.fetch.mockResolvedValue(response('{not json', 401));

    await expect(cartApi.get()).rejects.toMatchObject({
      name: 'ApiError',
      status: 401,
      message: 'Request failed (401).',
    });
    expect(onExpired).toHaveBeenCalledTimes(1);
    expect(onExpired.mock.calls[0][0]).toMatchObject({ status: 401 });
  });

  it('keeps the HTTP status when an error response body cannot be read', async () => {
    globalThis.fetch.mockResolvedValue({
      ok: false,
      status: 503,
      text: jest.fn().mockRejectedValue(new Error('body unavailable')),
      headers: { get: () => 'application/json' },
    });

    await expect(cartApi.get()).rejects.toMatchObject({ status: 503 });
  });
});
