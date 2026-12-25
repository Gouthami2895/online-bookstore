import { afterEach, beforeEach, describe, expect, it, jest } from '@jest/globals';
import { cleanup, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom';
import { authApi } from '../src/api/authApi.js';
import AuthProvider from '../src/context/AuthProvider.jsx';
import useAuth from '../src/hooks/useAuth.js';
import Login from '../src/pages/auth/Login.jsx';
import Register from '../src/pages/auth/Register.jsx';
import ProtectedRoute from '../src/components/auth/ProtectedRoute.jsx';
import { request } from '../src/api/apiClient.js';

jest.mock('../src/api/authApi.js', () => ({
  authApi: {
    me: jest.fn(),
    login: jest.fn(),
    register: jest.fn(),
    logout: jest.fn(),
  },
}));

function AuthStatus() {
  const { user, loading, login, logout } = useAuth();
  return (
    <>
      <p data-testid="auth-state">
        {loading ? 'Checking session' : user ? user.email : 'Signed out'}
      </p>
      <button onClick={() => login('reader@example.com', 'Password123')}>Log in</button>
      <button onClick={logout}>Log out</button>
    </>
  );
}

function LocationText() {
  const location = useLocation();
  return (
    <p data-testid="location">
      {location.pathname}
      {location.search}|{location.state?.from || ''}
    </p>
  );
}

function renderAuth(element, initialEntry = '/') {
  return render(
    <MemoryRouter initialEntries={[initialEntry]}>
      <AuthProvider>{element}</AuthProvider>
    </MemoryRouter>,
  );
}

beforeEach(() => {
  jest.clearAllMocks();
  authApi.me.mockRejectedValue(Object.assign(new Error('Sign in required'), { status: 401 }));
  authApi.login.mockResolvedValue(undefined);
  authApi.register.mockResolvedValue(undefined);
  authApi.logout.mockResolvedValue(undefined);
});

afterEach(() => {
  cleanup();
  jest.restoreAllMocks();
});

describe('authentication provider and pages', () => {
  it('verifies the session once and exposes the current user through useAuth', async () => {
    let resolveSession;
    authApi.me.mockReturnValue(
      new Promise((resolve) => {
        resolveSession = resolve;
      }),
    );
    renderAuth(<AuthStatus />);

    expect(screen.getByTestId('auth-state')).toHaveTextContent('Checking session');
    expect(authApi.me).toHaveBeenCalledTimes(1);
    resolveSession({ email: 'reader@example.com' });
    await expect(screen.findByText('reader@example.com')).resolves.toBeTruthy();
  });

  it('updates context after successful login and clears it after logout', async () => {
    authApi.me
      .mockRejectedValueOnce(Object.assign(new Error('Sign in required'), { status: 401 }))
      .mockResolvedValueOnce({ email: 'reader@example.com' });
    renderAuth(<AuthStatus />);
    expect(await screen.findByText('Signed out')).toBeTruthy();

    await userEvent.click(screen.getByRole('button', { name: 'Log in' }));
    expect(await screen.findByText('reader@example.com')).toBeTruthy();

    await userEvent.click(screen.getByRole('button', { name: 'Log out' }));
    await waitFor(() => expect(screen.getByTestId('auth-state')).toHaveTextContent('Signed out'));
    expect(authApi.logout).toHaveBeenCalledTimes(1);
  });

  it('shows invalid credentials on the login form without treating them as session expiry', async () => {
    authApi.login.mockRejectedValue(
      Object.assign(new Error('Invalid email or password'), { status: 401 }),
    );
    renderAuth(
      <Routes>
        <Route
          path="/login"
          element={
            <>
              <Login />
              <LocationText />
            </>
          }
        />
      </Routes>,
      '/login',
    );

    await userEvent.type(screen.getByLabelText('Email'), 'reader@example.com');
    await userEvent.type(screen.getByLabelText('Password'), 'wrong-password');
    await userEvent.click(screen.getByRole('button', { name: 'Sign in' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('Invalid email or password');
    expect(screen.getByTestId('location')).toHaveTextContent('/login');
  });

  it('renders backend registration validation errors beside the form', async () => {
    authApi.register.mockRejectedValue(
      Object.assign(new Error('Validation failed'), {
        status: 400,
        validationErrors: { email: 'Email already registered' },
      }),
    );
    renderAuth(<Register />, '/register');

    await userEvent.type(screen.getByLabelText('Name'), 'Reader');
    await userEvent.type(screen.getByLabelText('Email'), 'reader@example.com');
    await userEvent.type(screen.getByLabelText('Password'), 'Password123');
    await userEvent.click(screen.getByRole('button', { name: 'Register' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('email: Email already registered');
  });

  it('redirects a protected route to login and retains its destination', async () => {
    renderAuth(
      <Routes>
        <Route path="/login" element={<LocationText />} />
        <Route
          path="*"
          element={
            <ProtectedRoute>
              <p>Protected content</p>
            </ProtectedRoute>
          }
        />
      </Routes>,
      '/orders/42?filter=placed#items',
    );

    await waitFor(() =>
      expect(screen.getByTestId('location')).toHaveTextContent(
        '/login|/orders/42?filter=placed#items',
      ),
    );
    expect(screen.queryByText('Protected content')).not.toBeInTheDocument();
  });

  it('redirects authenticated requests on session expiry and preserves query parameters', async () => {
    authApi.me.mockResolvedValue({ email: 'reader@example.com' });
    globalThis.fetch = jest.fn().mockResolvedValue({
      ok: false,
      status: 401,
      text: async () => JSON.stringify({ message: 'Authentication required' }),
      headers: { get: () => 'application/json' },
    });
    function ExpireSession() {
      return (
        <button onClick={() => request('/cart', { authenticated: true }).catch(() => {})}>
          Request private data
        </button>
      );
    }

    renderAuth(
      <Routes>
        <Route path="/login" element={<LocationText />} />
        <Route path="/cart" element={<ExpireSession />} />
      </Routes>,
      '/cart?tab=history',
    );
    await userEvent.click(await screen.findByRole('button', { name: 'Request private data' }));

    expect(await screen.findByTestId('location')).toHaveTextContent('/login|/cart?tab=history');
  });

  it('requires the authentication provider when useAuth is called', () => {
    function UnprovidedAuth() {
      useAuth();
      return null;
    }
    const consoleError = jest.spyOn(console, 'error').mockImplementation(() => {});
    expect(() =>
      render(
        <MemoryRouter>
          <UnprovidedAuth />
        </MemoryRouter>,
      ),
    ).toThrow('useAuth must be used inside AuthProvider.');
    consoleError.mockRestore();
  });
});
