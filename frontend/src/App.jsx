import { useEffect, useState } from 'react';
import { Link, NavLink, Navigate, Route, Routes, useLocation, useNavigate } from 'react-router-dom';
import { api } from './api/bookstore.js';
import { ErrorMessage, Loading } from './components/common.jsx';
import Catalog from './pages/Catalog.jsx';
import AuthPage from './pages/AuthPage.jsx';
import Cart from './pages/Cart.jsx';
import { Orders, OrderDetail } from './pages/Orders.jsx';

function PrivateRoute({ user, children }) {
  const location = useLocation();
  return user ? children : <Navigate to="/login" replace state={{ from: location.pathname }} />;
}

export default function App() {
  const [user, setUser] = useState(null);
  const [checking, setChecking] = useState(true);
  const [sessionError, setSessionError] = useState(null);
  const [loggingOut, setLoggingOut] = useState(false);
  const navigate = useNavigate();
  const location = useLocation();

  useEffect(() => {
    const controller = new AbortController();
    api.me(controller.signal)
      .then(setUser)
      .catch(error => {
        if (error.name !== 'AbortError' && error.status !== 401) setSessionError(error);
      })
      .finally(() => { if (!controller.signal.aborted) setChecking(false); });
    return () => controller.abort();
  }, []);

  // Protected requests return 401 if the session expires; never trust UI state alone.
  function onProtectedError(error) {
    if (error.status === 401) {
      setUser(null);
      navigate('/login', { replace: true, state: { from: location.pathname, message: 'Please sign in again.' } });
      return true;
    }
    return false;
  }

  async function logout() {
    if (loggingOut) return;
    setLoggingOut(true);
    setSessionError(null);
    try {
      await api.logout();
      setUser(null);
      navigate('/');
    } catch (error) {
      if (!onProtectedError(error)) setSessionError(error);
    } finally {
      setLoggingOut(false);
    }
  }

  return <>
    <header className="site-header">
      <div className="header-inner">
        <Link className="brand" to="/">bookstore<span>.</span></Link>
        <nav aria-label="Main navigation">
          <NavLink to="/" end>Books</NavLink>
          {user && <><NavLink to="/cart">Cart</NavLink><NavLink to="/orders">Orders</NavLink></>}
          {!checking && !user && <><NavLink to="/login">Sign in</NavLink><NavLink to="/register">Register</NavLink></>}
        </nav>
        {user && <div className="account"><span title={user.email}>{user.email}</span>
          <button className="secondary small" onClick={logout} disabled={loggingOut}>{loggingOut ? 'Signing out…' : 'Sign out'}</button>
        </div>}
      </div>
    </header>
    <main className="container">
      <ErrorMessage error={sessionError} />
      {checking ? <Loading /> : <Routes>
        <Route path="/" element={<Catalog user={user} onProtectedError={onProtectedError} />} />
        <Route path="/login" element={user ? <Navigate to="/" replace /> : <AuthPage key="login" mode="login" onLogin={setUser} />} />
        <Route path="/register" element={user ? <Navigate to="/" replace /> : <AuthPage key="register" mode="register" onLogin={setUser} />} />
        <Route path="/cart" element={<PrivateRoute user={user}><Cart onProtectedError={onProtectedError} /></PrivateRoute>} />
        <Route path="/orders" element={<PrivateRoute user={user}><Orders onProtectedError={onProtectedError} /></PrivateRoute>} />
        <Route path="/orders/:id" element={<PrivateRoute user={user}><OrderDetail onProtectedError={onProtectedError} /></PrivateRoute>} />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>}
    </main>
  </>;
}
