import { NavLink } from 'react-router-dom';
import useAuth from '../../hooks/useAuth.js';

export default function Navigation() {
  const { user, loading } = useAuth();

  return (
    <nav aria-label="Main navigation">
      <NavLink to="/" end>
        Books
      </NavLink>
      {user && (
        <>
          <NavLink to="/cart">Cart</NavLink>
          <NavLink to="/orders">Orders</NavLink>
        </>
      )}
      {!loading && !user && (
        <>
          <NavLink to="/login">Sign in</NavLink>
          <NavLink to="/register">Register</NavLink>
        </>
      )}
    </nav>
  );
}
