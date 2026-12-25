import { API_BASE, API_ENDPOINTS } from '../constants/apiEndpoints.js';
import { HTTP_STATUS } from '../constants/httpStatus.js';

export class ApiError extends Error {
  constructor(status, message, validationErrors = {}) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.validationErrors = validationErrors;
  }
}

export class NetworkError extends Error {
  constructor(message) {
    super(message);
    this.name = 'NetworkError';
  }
}

let unauthorizedHandler = () => {};

export function setUnauthorizedHandler(handler) {
  unauthorizedHandler = handler;
  return () => {
    if (unauthorizedHandler === handler) unauthorizedHandler = () => {};
  };
}

async function readResponse(response) {
  let raw;
  try {
    raw = await response.text();
  } catch {
    if (!response.ok) return undefined;
    throw new Error('Unexpected server response. Check the API proxy.');
  }
  if (!raw) return undefined;

  if (!response.headers.get('content-type')?.includes('json')) {
    if (response.ok) throw new Error('Unexpected server response. Check the API proxy.');
    return undefined;
  }

  try {
    return JSON.parse(raw);
  } catch {
    if (response.ok) throw new Error('Unexpected server response. Check the API proxy.');
    return undefined;
  }
}

async function fetchResponse(path, options) {
  try {
    return await fetch(`${API_BASE}${path}`, {
      ...options,
      credentials: 'include',
    });
  } catch (error) {
    if (error.name === 'AbortError') throw error;
    throw new NetworkError('Cannot reach the bookstore server. Check that Spring Boot is running.');
  }
}

export async function request(
  path,
  { method = 'GET', json, form, signal, headers: extraHeaders = {}, authenticated = false } = {},
) {
  const headers = { Accept: 'application/json', ...extraHeaders };
  let body;

  if (json !== undefined) {
    headers['Content-Type'] = 'application/json';
    body = JSON.stringify(json);
  } else if (form !== undefined) {
    headers['Content-Type'] = 'application/x-www-form-urlencoded';
    body = new URLSearchParams(form);
  }

  if (!['GET', 'HEAD', 'OPTIONS'].includes(method)) {
    const csrf = await request(API_ENDPOINTS.auth.csrf, { signal });
    if (!csrf?.headerName || !csrf?.token) {
      throw new Error('Could not obtain the security token.');
    }
    headers[csrf.headerName] = csrf.token;
  }

  const response = await fetchResponse(path, { method, headers, body, signal });
  const data = await readResponse(response);

  if (!response.ok) {
    const error = new ApiError(
      response.status,
      data?.message || `Request failed (${response.status}).`,
      data?.validationErrors,
    );
    if (authenticated && response.status === HTTP_STATUS.UNAUTHORIZED) unauthorizedHandler(error);
    throw error;
  }

  return data;
}
