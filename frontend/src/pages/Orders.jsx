import { useEffect, useState } from 'react';
import { Link, useLocation, useParams } from 'react-router-dom';
import { api } from '../api/bookstore.js';
import { dateTime, Empty, ErrorMessage, Loading, money, Status } from '../components/common.jsx';

export function Orders({ onProtectedError }) {
  const [orders, setOrders] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  useEffect(() => {
    const controller = new AbortController();
    api.orders(controller.signal).then(setOrders).catch(error => {
      if (error.name !== 'AbortError' && !onProtectedError(error)) setError(error);
    }).finally(() => { if (!controller.signal.aborted) setLoading(false); });
    return () => controller.abort();
  }, []);
  return <>
    <section className="intro"><div><h1>Your orders</h1><p>Track and review your purchases.</p></div><Link to="/">Browse books</Link></section>
    <ErrorMessage error={error} />
    {loading ? <Loading /> : !orders.length && !error ? <Empty title="No orders yet">Your placed orders will appear here.</Empty> :
      <div className="order-list">{orders.map(order => <article className="panel order-row" key={order.id}>
        <div><h2>Order #{order.id}</h2><p className="muted">{dateTime(order.createdAt)}</p></div>
        <Status status={order.status} /><strong>{money(order.totalAmount)}</strong>
        <Link className="button secondary" to={'/orders/' + order.id}>View details</Link>
      </article>)}</div>}
  </>;
}

export function OrderDetail({ onProtectedError }) {
  const { id } = useParams();
  // Keying content resets loading/error state when the order ID changes.
  return <OrderContent key={id} id={id} onProtectedError={onProtectedError} />;
}

function OrderContent({ id, onProtectedError }) {
  const location = useLocation();
  const [order, setOrder] = useState(null);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  useEffect(() => {
    const controller = new AbortController();
    api.order(id, controller.signal).then(setOrder).catch(error => {
      if (error.name !== 'AbortError' && !onProtectedError(error)) setError(error);
    }).finally(() => { if (!controller.signal.aborted) setLoading(false); });
    return () => controller.abort();
  }, [id]);

  async function cancel() {
    if (busy || !window.confirm('Cancel this order?')) return;
    setBusy(true); setError(null);
    try { setOrder(await api.cancelOrder(id)); }
    catch (error) { if (!onProtectedError(error)) setError(error); }
    finally { setBusy(false); }
  }
  return <>
    <Link to="/orders">← All orders</Link>
    <section className="intro"><div><h1>Order #{id}</h1>{order && <p>{dateTime(order.createdAt)}</p>}</div>{order && <Status status={order.status} />}</section>
    <ErrorMessage error={error} />
    {location.state?.placed && order && order.status !== 'CANCELLED' && <div className="notice success" role="status">Order placed successfully.</div>}
    {loading ? <Loading /> : order && <div className="cart-layout">
      <section className="panel"><h2>Order items</h2>
        {order.items.map(item => <article className="cart-item order-item" key={item.bookId}>
          <div><h3>{item.title}</h3><p className="muted">{money(item.unitPrice)} × {item.quantity}</p></div>
          <strong>{money(item.subtotal)}</strong>
        </article>)}
      </section>
      <aside className="panel summary"><h2>Order summary</h2>
        <div className="summary-line total"><span>Total</span><strong>{money(order.totalAmount)}</strong></div>
        {['PLACED', 'CONFIRMED'].includes(order.status) && <button className="danger" disabled={busy} onClick={cancel}>{busy ? 'Cancelling…' : 'Cancel order'}</button>}
        {order.status === 'CANCELLED' && <p className="muted">This order has been cancelled.</p>}
      </aside>
    </div>}
  </>;
}
