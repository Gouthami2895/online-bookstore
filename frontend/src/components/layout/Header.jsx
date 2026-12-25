import { Link } from 'react-router-dom';
import useAuth from '../../hooks/useAuth.js';
import Navigation from './Navigation.jsx';

export default function Header() {
  const { user, loggingOut, logout } = useAuth();

  return (
    <header className="site-header">
      <div className="header-inner">
        <Link className="brand" to="/">
          bookstore<span>.</span>
        </Link>
        <Navigation />
        {user && (
          <div className="account">
            <span title={user.email}>{user.email}</span>
            <button className="secondary small" onClick={logout} disabled={loggingOut}>
              {loggingOut ? 'Signing out…' : 'Sign out'}
            </button>
          </div>
        )}
      </div>
    </header>
  );
}
