import { Link } from 'react-router-dom';
import Empty from '../../components/common/Empty.jsx';
import ErrorMessage from '../../components/common/ErrorMessage.jsx';
import Loading from '../../components/common/Loading.jsx';
import QuantityControl from '../../components/common/QuantityControl.jsx';
import useAuth from '../../hooks/useAuth.js';
import useCart from '../../hooks/useCart.js';
import useCheckout from '../../hooks/useCheckout.js';
import { MAX_CART_QUANTITY } from '../../constants/cart.js';
import { formatCurrency } from '../../utils/currency.js';

export default function Cart() {
  const { user } = useAuth();
  const cartState = useCart(user.email);
  const checkout = useCheckout({
    email: user.email,
    cart: cartState.cart,
    cartLoading: cartState.initialLoading,
    cartStale: cartState.stale,
    cartBusy: cartState.busy,
    refreshCart: cartState.refresh,
    setCartStale: cartState.setStale,
  });
  const cart = cartState.cart;
  const controlsLocked =
    cartState.busy ||
    checkout.busy ||
    checkout.refreshing ||
    cartState.stale ||
    Boolean(checkout.attempt);
  const checkoutDisabled =
    checkout.busy ||
    checkout.refreshing ||
    cartState.initialLoading ||
    cartState.busy ||
    Boolean(checkout.attempt?.conflict) ||
    (!checkout.attempt &&
      (cartState.stale || !cart || !cart.items.length || checkout.requiresConfirmation));

  function refreshButton(label = 'Refresh cart') {
    return (
      <button
        type="button"
        className="secondary"
        disabled={checkout.refreshing || cartState.busy}
        onClick={checkout.retryCartRefresh}
      >
        {label}
      </button>
    );
  }

  return (
    <>
      <section className="intro">
        <div>
          <h1>Your cart</h1>
          <p>Review your books before placing an order.</p>
        </div>
        <Link to="/">Continue shopping</Link>
      </section>
      <ErrorMessage error={checkout.error || cartState.error} />
      {cartState.stale && !checkout.attempt?.conflict && refreshButton()}
      {cartState.initialLoading ? (
        <Loading />
      ) : !cart ? (
        checkout.attempt && !checkout.attempt.conflict ? (
          <aside className="panel summary">
            <p>
              Your previous checkout attempt is unresolved. Retry it with the same request details.
            </p>
            <button
              type="button"
              disabled={
                checkout.busy || checkout.refreshing || cartState.busy || cartState.initialLoading
              }
              onClick={checkout.checkout}
            >
              {checkout.busy ? 'Please wait…' : 'Retry checkout'}
            </button>
            {refreshButton()}
          </aside>
        ) : (
          refreshButton()
        )
      ) : !cart.items.length && !checkout.attempt ? (
        <Empty title="Your cart is empty">Add a book from the catalog to get started.</Empty>
      ) : (
        <div className={`cart-layout${cartState.busy ? ' is-mutating' : ''}`}>
          <section className="panel">
            <div className="panel-heading">
              <h2>Items ({cart.totalQuantity})</h2>
              <button
                type="button"
                className="text-button"
                disabled={controlsLocked}
                onClick={cartState.clearCart}
              >
                Clear cart
              </button>
            </div>
            {!cart.items.length && (
              <p className="muted">
                The cart is empty. Retry the unresolved checkout request to confirm its result.
              </p>
            )}
            {cart.items.map((item) => (
              <article
                className="cart-item"
                key={item.bookId}
                aria-busy={cartState.pendingBookId === item.bookId}
              >
                <div>
                  <h3>{item.title}</h3>
                  <p className="muted">{formatCurrency(item.price)} each</p>
                </div>
                <div className="item-controls">
                  <QuantityControl
                    title={item.title}
                    quantity={item.quantity}
                    canIncrease={
                      item.quantity <
                      Math.min(item.stockQuantity ?? MAX_CART_QUANTITY, MAX_CART_QUANTITY)
                    }
                    disabled={controlsLocked}
                    removeAtOne
                    onDecrease={() => cartState.updateItem(item.bookId, item.quantity - 1)}
                    onIncrease={() => cartState.updateItem(item.bookId, item.quantity + 1)}
                    onRemove={() => cartState.removeItem(item.bookId)}
                  />
                </div>
                <strong>{formatCurrency(item.subtotal)}</strong>
              </article>
            ))}
          </section>
          <aside className="panel summary">
            <h2>Order summary</h2>
            <div className="summary-line">
              <span>Books</span>
              <span>{cart.totalQuantity}</span>
            </div>
            <div className="summary-line total">
              <span>Total</span>
              <strong>{formatCurrency(cart.totalPrice)}</strong>
            </div>
            {checkout.requiresConfirmation && (
              <button
                type="button"
                className="secondary"
                disabled={controlsLocked}
                onClick={checkout.confirmSummary}
              >
                I confirm this updated summary
              </button>
            )}
            {checkout.attempt?.conflict && refreshButton('Refresh cart to continue')}
            {!checkout.attempt?.conflict && (
              <button
                type="button"
                className={`checkout-button${cartState.busy || checkout.refreshing ? ' cart-updating' : ''}`}
                disabled={checkoutDisabled}
                aria-busy={checkout.busy}
                onClick={checkout.checkout}
              >
                {checkout.busy
                  ? 'Placing order...'
                  : checkout.attempt
                    ? 'Retry checkout'
                    : 'Place order'}
              </button>
            )}
            {checkout.attempt && !checkout.attempt.conflict && (
              <p className="muted">
                A previous checkout attempt is unresolved. Cart changes are paused until it is
                retried.
              </p>
            )}
            <p className="muted">Demo checkout. No payment collected.</p>
          </aside>
        </div>
      )}
    </>
  );
}
