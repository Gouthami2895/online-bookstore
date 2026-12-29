import { Navigate, Route, Routes } from 'react-router-dom';
import ProtectedRoute from './components/auth/ProtectedRoute.jsx';
import ErrorMessage from './components/common/ErrorMessage.jsx';
import Loading from './components/common/Loading.jsx';
import Header from './components/layout/Header.jsx';
import useAuth from './hooks/useAuth.js';
import Login from './pages/auth/Login.jsx';
import Register from './pages/auth/Register.jsx';
import Cart from './pages/cart/Cart.jsx';
import Catalog from './pages/books/Catalog.jsx';
import OrderDetail from './pages/orders/OrderDetail.jsx';
import Payment from './pages/payment/Payment.jsx';
import Orders from './pages/orders/Orders.jsx';

export default function App() {
  const { user, loading, sessionError } = useAuth();

  return (
    <>
      <Header />
      <main className="container">
        <ErrorMessage error={sessionError} />
        {loading ? (
          <Loading />
        ) : (
          <Routes>
            <Route path="/" element={<Catalog />} />
            <Route path="/login" element={user ? <Navigate to="/" replace /> : <Login />} />
            <Route path="/register" element={user ? <Navigate to="/" replace /> : <Register />} />
            <Route
              path="/cart"
              element={
                <ProtectedRoute>
                  <Cart />
                </ProtectedRoute>
              }
            />
            <Route
              path="/payment"
              element={
                <ProtectedRoute>
                  <Payment key={user?.email} />
                </ProtectedRoute>
              }
            />
            <Route
              path="/orders"
              element={
                <ProtectedRoute>
                  <Orders />
                </ProtectedRoute>
              }
            />
            <Route
              path="/orders/:id"
              element={
                <ProtectedRoute>
                  <OrderDetail />
                </ProtectedRoute>
              }
            />
            <Route path="*" element={<Navigate to="/" replace />} />
          </Routes>
        )}
      </main>
    </>
  );
}
