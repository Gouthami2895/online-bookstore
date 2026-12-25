import { useEffect, useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { authApi } from '../api/authApi.js';
import { setUnauthorizedHandler } from '../api/apiClient.js';
import { HTTP_STATUS } from '../constants/httpStatus.js';
import AuthContext from './AuthContext.jsx';

export default function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);
  const [sessionError, setSessionError] = useState(null);
  const [loggingOut, setLoggingOut] = useState(false);
  const navigate = useNavigate();
  const location = useLocation();

  useEffect(() => {
    const controller = new AbortController();
    authApi
      .me(controller.signal)
      .then(setUser)
      .catch((error) => {
        if (error.name !== 'AbortError' && error.status !== HTTP_STATUS.UNAUTHORIZED) {
          setSessionError(error);
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false);
      });
    return () => controller.abort();
  }, []);

  useEffect(
    () =>
      setUnauthorizedHandler(() => {
        setUser(null);
        const from = `${location.pathname}${location.search}${location.hash}`;
        navigate('/login', { replace: true, state: { from, message: 'Please sign in again.' } });
      }),
    [location, navigate],
  );

  async function login(email, password) {
    await authApi.login(email, password);
    const currentUser = await authApi.me();
    setUser(currentUser);
    setSessionError(null);
    return currentUser;
  }

  async function register(data) {
    await authApi.register(data);
  }

  async function logout() {
    if (loggingOut) return;
    setLoggingOut(true);
    setSessionError(null);
    try {
      await authApi.logout();
      setUser(null);
      navigate('/', { replace: true });
    } catch (error) {
      if (error.status !== HTTP_STATUS.UNAUTHORIZED) setSessionError(error);
    } finally {
      setLoggingOut(false);
    }
  }

  return (
    <AuthContext.Provider
      value={{ user, loading, sessionError, loggingOut, login, register, logout }}
    >
      {children}
    </AuthContext.Provider>
  );
}
