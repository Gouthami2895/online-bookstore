import React from 'react';
import { createRoot } from 'react-dom/client';
import { BrowserRouter } from 'react-router-dom';
import App from './App.jsx';
import AuthProvider from './context/AuthProvider.jsx';
import { CheckoutProvider } from './context/CheckoutProvider.jsx';
import './styles/global.css';
import './styles/layout.css';
import './styles/common.css';
import './styles/auth.css';
import './styles/catalog.css';
import './styles/cart.css';
import './styles/orders.css';

createRoot(document.getElementById('root')).render(
  <React.StrictMode>
    <BrowserRouter>
      <AuthProvider>
        <CheckoutProvider>
          <App />
        </CheckoutProvider>
      </AuthProvider>
    </BrowserRouter>
  </React.StrictMode>,
);
