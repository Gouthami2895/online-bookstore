import { test } from 'node:test';
import assert from 'node:assert/strict';
import { api, ApiError } from '../src/api/bookstore.js';

const json = (value, status = 200) => new Response(JSON.stringify(value), {
  status, headers: { 'Content-Type': 'application/json' },
});
const empty = status => new Response(null, { status });

function mockFetch(t, handler) {
  const calls = [];
  t.mock.method(globalThis, 'fetch', async (url, options) => {
    calls.push({ url, ...options });
    return handler(url, options);
  });
  return calls;
}

test('public books and current user GET requests use cookies but no CSRF token', async t => {
  const calls = mockFetch(t, url => json(url.endsWith('/me') ? { email: 'a@b.com' } : [{ id: 1 }]));
  assert.deepEqual(await api.books(), [{ id: 1 }]);
  assert.deepEqual(await api.me(), { email: 'a@b.com' });
  assert.deepEqual(calls.map(c => c.url), ['/api/books', '/api/auth/me']);
  assert.ok(calls.every(c => c.credentials === 'include' && c.method === 'GET' && !c.headers['X-CSRF-TOKEN']));
});

test('register is JSON, login is form encoded; each mutation fetches a fresh CSRF token', async t => {
  let tokens = 0;
  const calls = mockFetch(t, url => url.endsWith('/csrf')
    ? json({ token: 'token-' + ++tokens, headerName: 'X-CSRF-TOKEN' })
    : empty(url.endsWith('/register') ? 201 : 200));
  const user = { name: 'Test User', email: 'a@b.com', password: 'Password@123' };
  assert.equal(await api.register(user), undefined);
  assert.equal(await api.login(user.email, user.password), undefined);
  assert.equal(calls[1].url, '/api/auth/register');
  assert.deepEqual(JSON.parse(calls[1].body), user);
  assert.equal(calls[1].headers['Content-Type'], 'application/json');
  assert.equal(calls[3].url, '/api/auth/login');
  assert.equal(calls[3].headers['Content-Type'], 'application/x-www-form-urlencoded');
  assert.equal(calls[3].body.get('email'), user.email);
  assert.equal(calls[3].body.get('password'), user.password);
  assert.equal(calls[1].headers['X-CSRF-TOKEN'], 'token-1');
  assert.equal(calls[3].headers['X-CSRF-TOKEN'], 'token-2');
  assert.ok(calls.every(c => c.credentials === 'include'));
});

test('cart, order and logout requests use the correct endpoints, verbs and bodies', async t => {
  const calls = mockFetch(t, (url, options) => {
    if (url.endsWith('/csrf')) return json({ token: 't', headerName: 'X-CSRF-TOKEN' });
    if (options.method === 'GET') return json({});
    if (url.endsWith('/orders') || url.endsWith('/cancel')) return json({ id: 7 }, options.method === 'POST' ? 201 : 200);
    return empty(204);
  });
  await api.cart(); await api.addItem(3, 2); await api.updateItem(3, 4);
  await api.removeItem(3); await api.clearCart();
  assert.deepEqual(await api.placeOrder(), { id: 7 });
  await api.orders(); await api.order(7);
  await api.cancelOrder(7); await api.logout();
  const actual = calls.filter(c => !c.url.endsWith('/csrf'));
  assert.deepEqual(actual.map(c => [c.method, c.url]), [
    ['GET', '/api/cart'], ['POST', '/api/cart/items'],
    ['PUT', '/api/cart/items/3'], ['DELETE', '/api/cart/items/3'],
    ['DELETE', '/api/cart'], ['POST', '/api/orders'],
    ['GET', '/api/orders'], ['GET', '/api/orders/7'],
    ['PATCH', '/api/orders/7/cancel'], ['POST', '/api/auth/logout'],
  ]);
  assert.deepEqual(JSON.parse(actual[1].body), { bookId: 3, quantity: 2 });
  assert.deepEqual(JSON.parse(actual[2].body), { quantity: 4 });
  assert.ok(actual.slice(3).every(c => c.body === undefined));
  assert.ok(actual.filter(c => c.method !== 'GET').every(c => c.headers['X-CSRF-TOKEN'] === 't'));
});

test('backend errors preserve status, message and validation fields', async t => {
  mockFetch(t, url => url.endsWith('/csrf') ? json({ token: 't', headerName: 'X-CSRF-TOKEN' }) :
    json({ message: 'Validation failed', validationErrors: { quantity: 'must be greater than 0' } }, 400));
  await assert.rejects(api.addItem(1, 0), error => error instanceof ApiError &&
    error.status === 400 && error.message === 'Validation failed' && !!error.validationErrors.quantity);
});

test('unauthenticated current-user check returns 401', async t => {
  mockFetch(t, () => json({ message: 'Authentication required' }, 401));
  await assert.rejects(api.me(), error => error instanceof ApiError && error.status === 401);
});

test('failed CSRF request prevents mutation; never automatically retries a write', async t => {
  const calls = mockFetch(t, () => json({ message: 'Unavailable' }, 503));
  await assert.rejects(api.placeOrder(), error => error.status === 503);
  assert.equal(calls.length, 1);
});

test('network failure gives a useful error', async t => {
  mockFetch(t, () => { throw new TypeError('failed to fetch'); });
  await assert.rejects(api.books(), /Cannot reach the bookstore server/);
});
