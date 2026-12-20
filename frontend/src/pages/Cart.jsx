import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { api } from '../api/bookstore.js';
import { Empty, ErrorMessage, Loading, money } from '../components/common.jsx';

export default function Cart({ onProtectedError }) {
  const [cart, setCart] = useState(null);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const navigate = useNavigate();

  useEffect(() => {
    const controller = new AbortController();
    api.cart(controller.signal).then(setCart).catch(error => {
      if (error.name !== 'AbortError' && !onProtectedError(error)) setError(error);
    }).finally(() => { if (!controller.signal.aborted) setLoading(false); });
    return () => controller.abort();
    // This route loads once on mount.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  async function mutate(action, checkout = false) {
    if (busy) return;
    setBusy(true); setError(null);
    try {
      const result = await action();
      if (checkout) navigate('/orders/' + result.id, { replace: true, state: { placed: true } });
      else setCart(await api.cart());
    } catch (error) {
      if (!onProtectedError(error)) setError(error);
    } finally { setBusy(false); }
  }

  return <>
    <section className="intro"><div><h1>Your cart</h1><p>Review your books before placing an order.</p></div><Link to="/">Continue shopping</Link></section>
    <ErrorMessage error={error} />
    {loading ? <Loading /> : !cart ? null : !cart.items.length ? <Empty title="Your cart is empty">Add a book from the catalog to get started.</Empty> :
      <div className="cart-layout">
        <section className="panel">
          <div className="panel-heading"><h2>Items ({cart.totalQuantity})</h2><button className="text-button" disabled={busy} onClick={() => { if (window.confirm('Remove all items from your cart?')) mutate(api.clearCart); }}>Clear cart</button></div>
          {cart.items.map(item => <article className="cart-item" key={item.bookId}>
            <div><h3>{item.title}</h3><p className="muted">{money(item.price)} each</p></div>
            <div className="item-controls">
              <div className="quantity" aria-label={'Quantity for ' + item.title}>
                <button aria-label={'Decrease ' + item.title} className="secondary" disabled={busy || item.quantity <= 1} onClick={() => mutate(() => api.updateItem(item.bookId, item.quantity - 1))}>−</button>
                <span>{item.quantity}</span>
                <button aria-label={'Increase ' + item.title} className="secondary" disabled={busy || item.quantity >= 99} onClick={() => mutate(() => api.updateItem(item.bookId, item.quantity + 1))}>+</button>
              </div>
              <button className="text-button" disabled={busy} onClick={() => mutate(() => api.removeItem(item.bookId))}>Remove</button>
            </div>
            <strong>{money(item.subtotal)}</strong>
          </article>)}
        </section>
        <aside className="panel summary">
          <h2>Order summary</h2>
          <div className="summary-line"><span>Books</span><span>{cart.totalQuantity}</span></div>
          <div className="summary-line total"><span>Total</span><strong>{money(cart.totalPrice)}</strong></div>
          <button disabled={busy} onClick={() => mutate(api.placeOrder, true)}>{busy ? 'Please wait…' : 'Place order'}</button>
          <p className="muted">Demo checkout. No payment collected.</p>
        </aside>
      </div>}
  </>;
}
