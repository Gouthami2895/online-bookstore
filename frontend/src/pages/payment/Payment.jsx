import PaymentForm from './PaymentForm.jsx';
import { useState } from 'react';
import { Link } from 'react-router-dom';
import Empty from '../../components/common/Empty.jsx';
import ErrorMessage from '../../components/common/ErrorMessage.jsx';
import Loading from '../../components/common/Loading.jsx';
import { PAYMENT_METHODS } from '../../constants/paymentMethods.js';
import useAuth from '../../hooks/useAuth.js';
import useCheckout from '../../hooks/useCheckout.js';
import { formatCurrency } from '../../utils/currency.js';

export default function Payment() {
  const { user } = useAuth();
  const checkout = useCheckout(user.email);
  const { cartState, attempt, busy, refreshing, requiresConfirmation } = checkout;
  const { cart, initialLoading, stale } = cartState;
  const [selection, setSelection] = useState('');
  const method = attempt?.body?.paymentMethod || selection;
  const locked = busy || refreshing;
  const retry = attempt && !attempt.conflict;
  const showSummary =
    cart?.items.length > 0 && (!retry || attempt.body?.cartVersion === cart.cartVersion);

  if (initialLoading) return <Loading />;
  if (attempt?.invalid)
    return (
      <section className="panel summary">
        <h1>Check your previous order</h1>
        <p>
          The saved checkout details are incomplete. Check your{' '}
          <Link to="/orders">order history</Link> before discarding this attempt and starting again.
        </p>
        <button onClick={checkout.discardAttempt}>Discard old attempt</button>
      </section>
    );

  return (
    <>
      <section className="intro">
        <div>
          <h1>Payment</h1>
          <p>Simulated payment only. No real money will be charged.</p>
        </div>
        <Link to="/cart">Back to cart</Link>
        <Link to="/">Continue shopping</Link>
      </section>
      <ErrorMessage error={checkout.error || cartState.error} />
      {(stale || attempt?.conflict) && (
        <button disabled={locked} onClick={checkout.retryCartRefresh}>
          Refresh cart to continue
        </button>
      )}
      {cart && !cart.items.length && !retry && (
        <Empty title="Your cart is empty">Add a book before paying.</Empty>
      )}
      {(showSummary || retry) && (
        <div className="cart-layout">
          <section className="panel summary">
            <h2>Order summary</h2>
            {retry && !busy && (
              <p>Retry the original checkout to check its result. Any newer cart is separate.</p>
            )}
            {showSummary ? (
              <>
                {cart.items.map((item) => (
                  <div key={item.bookId} className="summary-line">
                    <span>
                      {item.title} &times; {item.quantity}
                    </span>
                    <strong>{formatCurrency(item.subtotal)}</strong>
                  </div>
                ))}
                <div className="summary-line total">
                  <span>Total</span>
                  <strong>{formatCurrency(cart.totalPrice)}</strong>
                </div>
              </>
            ) : (
              <p>The original cart summary is unavailable.</p>
            )}
            {!attempt && requiresConfirmation && (
              <>
                <p>The cart changed. Review the updated items and total.</p>
                <button disabled={locked || stale} onClick={checkout.confirmSummary}>
                  I confirm this updated summary
                </button>
              </>
            )}
          </section>
          <aside className="panel summary">
            <fieldset className="payment-methods" disabled={locked || Boolean(attempt)}>
              <legend>Payment method</legend>
              {Object.entries(PAYMENT_METHODS).map(([value, label]) => (
                <label key={value}>
                  <input
                    type="radio"
                    name="paymentMethod"
                    value={value}
                    checked={method === value}
                    onChange={() => setSelection(value)}
                  />
                  {label}
                </label>
              ))}
            </fieldset>
            {!attempt?.conflict && (
              <PaymentForm
                key={method}
                method={method}
                retry={retry}
                busy={busy}
                disabled={refreshing || (!retry && (requiresConfirmation || stale))}
                onPay={checkout.checkout}
              />
            )}
          </aside>
        </div>
      )}
    </>
  );
}
