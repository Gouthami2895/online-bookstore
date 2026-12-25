import { Navigate, useLocation } from 'react-router-dom';
import useAuth from '../../hooks/useAuth.js';

export default function ProtectedRoute({ children }) {
  const { user } = useAuth();
  const location = useLocation();
  const destination = `${location.pathname}${location.search}${location.hash}`;
  return user ? children : <Navigate to="/login" replace state={{ from: destination }} />;
}
