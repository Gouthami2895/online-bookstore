import { Link } from 'react-router-dom';

export const money = value => new Intl.NumberFormat('en-IN', {
  style: 'currency', currency: 'INR', maximumFractionDigits: 2,
}).format(value);

export const dateTime = value => new Date(value).toLocaleString('en-IN', {
  dateStyle: 'medium', timeStyle: 'short',
});

export function ErrorMessage({ error }) {
  if (!error) return null;
  return <div className="notice error" role="alert">
    {error.message || error}
    {error.validationErrors && Object.keys(error.validationErrors).length > 0 &&
      <ul>{Object.entries(error.validationErrors).map(([field, message]) =>
        <li key={field}>{field}: {message}</li>)}</ul>}
  </div>;
}

export function Loading() {
  return <p className="muted" role="status">Loading…</p>;
}

export function Empty({ title, children, to = '/', action = 'Browse books' }) {
  return <div className="empty">
    <h2>{title}</h2><p>{children}</p><Link className="button" to={to}>{action}</Link>
  </div>;
}

export function Status({ status }) {
  return <span className={'status ' + (status === 'CANCELLED' ? 'cancelled' : '')}>{status}</span>;
}
