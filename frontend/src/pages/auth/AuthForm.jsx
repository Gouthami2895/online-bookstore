import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import ErrorMessage from '../../components/common/ErrorMessage.jsx';
import useAuth from '../../hooks/useAuth.js';

export default function AuthForm({ registering = false }) {
  const [form, setForm] = useState({ name: '', email: '', password: '' });
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const { login, register } = useAuth();
  const location = useLocation();
  const navigate = useNavigate();
  const from = location.state?.from || '/';

  function updateField(event) {
    setForm((current) => ({ ...current, [event.target.name]: event.target.value }));
  }

  async function submit(event) {
    event.preventDefault();
    if (busy) return;
    setBusy(true);
    setError(null);

    try {
      if (registering) {
        await register({
          name: form.name.trim(),
          email: form.email.trim(),
          password: form.password,
        });
        navigate('/login', {
          replace: true,
          state: { from, message: 'Account created. Sign in to continue.' },
        });
      } else {
        await login(form.email.trim(), form.password);
        navigate(from, { replace: true });
      }
    } catch (submitError) {
      setError(submitError);
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="form-card">
      <h1>{registering ? 'Create an account' : 'Sign in'}</h1>
      <p className="muted">
        {registering ? 'Start your own reading list.' : 'Access your cart and orders.'}
      </p>
      {location.state?.message && (
        <p className="notice" role="status">
          {location.state.message}
        </p>
      )}
      <ErrorMessage error={error} />
      <form onSubmit={submit} className="form">
        {registering && (
          <label>
            Name
            <input
              name="name"
              autoComplete="name"
              required
              maxLength={255}
              value={form.name}
              onChange={updateField}
            />
          </label>
        )}
        <label>
          Email
          <input
            name="email"
            type="email"
            autoComplete="email"
            required
            maxLength={255}
            value={form.email}
            onChange={updateField}
          />
        </label>
        <label>
          Password
          <input
            name="password"
            type="password"
            autoComplete={registering ? 'new-password' : 'current-password'}
            required
            minLength={registering ? 8 : undefined}
            maxLength={registering ? 72 : undefined}
            value={form.password}
            onChange={updateField}
          />
        </label>
        {registering && (
          <small className="muted">At least 8 characters; maximum 72 UTF-8 bytes.</small>
        )}
        <button type="submit" disabled={busy}>
          {busy ? 'Please wait…' : registering ? 'Register' : 'Sign in'}
        </button>
      </form>
      <p className="muted">
        {registering ? 'Already registered? ' : 'New here? '}
        <Link to={registering ? '/login' : '/register'} state={{ from }}>
          {registering ? 'Sign in' : 'Create an account'}
        </Link>
      </p>
    </section>
  );
}
