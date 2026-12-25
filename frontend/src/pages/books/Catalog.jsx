import { Link, useNavigate } from 'react-router-dom';
import ErrorMessage from '../../components/common/ErrorMessage.jsx';
import Loading from '../../components/common/Loading.jsx';
import Pagination from '../../components/common/Pagination.jsx';
import QuantityControl from '../../components/common/QuantityControl.jsx';
import useAuth from '../../hooks/useAuth.js';
import useBooks from '../../hooks/useBooks.js';
import useCart from '../../hooks/useCart.js';
import useCheckoutState from '../../hooks/useCheckoutState.js';
import { MAX_CART_QUANTITY, MIN_CART_QUANTITY } from '../../constants/cart.js';
import { formatCurrency } from '../../utils/currency.js';

export default function Catalog() {
  const { user } = useAuth();
  const {
    books,
    setPage,
    search,
    displayedSearch,
    updateSearch,
    pagination,
    initialLoading,
    loading,
    error,
  } = useBooks();
  const cartState = useCart(user?.email);
  const { attempt: checkoutAttempt, confirmation } = useCheckoutState(user?.email);
  const navigate = useNavigate();
  const confirmationNeedsReview = Boolean(
    confirmation?.requiredVersion &&
    (confirmation.confirmedVersion !== confirmation.requiredVersion ||
      (!cartState.initialLoading && confirmation.confirmedVersion !== cartState.cart?.cartVersion)),
  );
  const cartActionsDisabled =
    cartState.initialLoading || cartState.stale || Boolean(checkoutAttempt);
  const items = cartState.cart?.items || [];
  const resultCount = pagination?.totalElements ?? books.length;
  const label = displayedSearch.trim()
    ? resultCount === 1
      ? 'result'
      : 'results'
    : resultCount === 1
      ? 'book'
      : 'books';

  function getCartItem(bookId) {
    return items.find((item) => item.bookId === bookId);
  }

  function addBook(book) {
    if (cartActionsDisabled) return;
    if (!user) {
      navigate('/login', {
        state: { from: '/', message: 'Sign in to add books to your cart.' },
      });
      return;
    }
    cartState.addItem(book.id);
  }

  function decrease(bookId, quantity) {
    if (cartActionsDisabled) return;
    if (quantity === MIN_CART_QUANTITY) return cartState.removeItem(bookId);
    return cartState.updateItem(bookId, quantity - 1);
  }

  function increase(bookId, quantity) {
    if (cartActionsDisabled) return;
    return cartState.updateItem(bookId, quantity + 1);
  }

  return (
    <>
      <section className="intro">
        <div>
          <h1>Explore the bookstore</h1>
          <p>Find your next programming read.</p>
        </div>
        <label className="search">
          Search books
          <input
            type="search"
            placeholder="Title or author"
            value={search}
            onChange={(event) => updateSearch(event.target.value)}
          />
        </label>
      </section>
      <ErrorMessage error={error || cartState.error} />
      {(checkoutAttempt || confirmationNeedsReview) && (
        <p className="notice" role="status">
          {checkoutAttempt
            ? 'A checkout request is unresolved. '
            : 'Confirm the updated cart summary before placing an order. '}
          <Link to="/cart">
            {checkoutAttempt
              ? 'Return to your cart to retry the same checkout'
              : 'Return to your cart'}
          </Link>
          {checkoutAttempt ? ' before changing cart items.' : '.'}
        </p>
      )}
      {cartState.stale && (
        <div className="notice" role="status">
          Cart details could not be verified. Refresh the cart before changing quantities.
          <button
            type="button"
            className="secondary"
            onClick={() => cartState.refresh().catch(() => {})}
          >
            Refresh cart
          </button>
        </div>
      )}
      {initialLoading ? (
        <Loading />
      ) : (
        <>
          <p className="muted result-count">
            {resultCount} {label}
          </p>
          {!books.length && !error && (
            <p>
              {displayedSearch.trim() ? 'No books match your search.' : 'No books are available.'}
            </p>
          )}
          <div aria-busy={loading} className={`book-grid${cartState.busy ? ' is-mutating' : ''}`}>
            {books.map((book) => {
              const item = getCartItem(book.id);
              const quantity = item?.quantity || 0;
              const stock = item?.stockQuantity ?? book.stockQuantity;

              return (
                <article className="book-card" key={book.id}>
                  <div className="book-heading">
                    <span className="stock">
                      {book.stockQuantity > 0 ? `${book.stockQuantity} in stock` : 'Out of stock'}
                    </span>
                    <h2>{book.title}</h2>
                    <p className="muted">{book.author}</p>
                  </div>
                  <div className="card-bottom">
                    <strong className="price">{formatCurrency(book.price)}</strong>
                    <div
                      className="catalog-action-slot"
                      aria-busy={cartState.pendingBookId === book.id}
                    >
                      {quantity > 0 ? (
                        <div className="catalog-actions">
                          <QuantityControl
                            title={book.title}
                            quantity={quantity}
                            canIncrease={quantity < Math.min(stock, MAX_CART_QUANTITY)}
                            disabled={cartActionsDisabled || cartState.busy}
                            onDecrease={() => decrease(book.id, quantity)}
                            onIncrease={() => increase(book.id, quantity)}
                          />
                        </div>
                      ) : (
                        <button
                          type="button"
                          className={[
                            cartState.pendingBookId === book.id ? 'is-loading' : '',
                            book.stockQuantity <= 0 ? 'out-of-stock' : '',
                          ]
                            .filter(Boolean)
                            .join(' ')}
                          aria-busy={cartState.pendingBookId === book.id}
                          disabled={
                            cartActionsDisabled || cartState.busy || book.stockQuantity <= 0
                          }
                          onClick={() => addBook(book)}
                        >
                          {cartState.pendingBookId === book.id ? 'Adding…' : 'Add to cart'}
                        </button>
                      )}
                    </div>
                  </div>
                </article>
              );
            })}
          </div>
          <Pagination
            page={pagination}
            onPageChange={setPage}
            disabled={loading}
            label="Book pages"
          />
        </>
      )}
    </>
  );
}
