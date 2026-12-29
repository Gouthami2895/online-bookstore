import { afterEach, beforeEach, describe, expect, it, jest } from '@jest/globals';
import { act, cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom';
import Catalog from '../src/pages/books/Catalog.jsx';
import App from '../src/App.jsx';
import Payment from '../src/pages/payment/Payment.jsx';
import Cart from '../src/pages/cart/Cart.jsx';
import { bookApi } from '../src/api/bookApi.js';
import { cartApi } from '../src/api/cartApi.js';
import { orderApi } from '../src/api/orderApi.js';
import { CheckoutProvider } from '../src/context/CheckoutProvider.jsx';

jest.mock('../src/api/bookApi.js', () => ({ bookApi: { list: jest.fn() } }));
jest.mock('../src/api/cartApi.js', () => ({
  cartApi: {
    get: jest.fn(),
    addItem: jest.fn(),
    updateItem: jest.fn(),
    removeItem: jest.fn(),
    clear: jest.fn(),
  },
}));
jest.mock('../src/api/orderApi.js', () => ({
  orderApi: { place: jest.fn(), list: jest.fn(), get: jest.fn(), cancel: jest.fn() },
}));
jest.mock('../src/hooks/useAuth.js', () => ({
  __esModule: true,
  default: jest.fn(),
}));
import useAuth from '../src/hooks/useAuth.js';

const book = { id: 1, title: 'Rust in Practice', author: 'A. Author', price: 20, stockQuantity: 4 };
const page = (content = [book], number = 0, totalPages = 1, totalElements = content.length) => ({
  content,
  number,
  size: 8,
  totalPages,
  totalElements,
  first: number === 0,
  last: number === totalPages - 1,
  empty: !content.length,
});
const cartItem = (quantity = 1, stockQuantity = 4) => ({
  bookId: 1,
  title: book.title,
  price: 20,
  quantity,
  stockQuantity,
  subtotal: quantity * 20,
});
const cartData = (items = [], cartVersion = 'cart-v1') => ({
  items,
  totalQuantity: items.reduce((total, item) => total + item.quantity, 0),
  totalPrice: items.reduce((total, item) => total + item.subtotal, 0),
  cartVersion,
});
function CurrentPath() {
  const location = useLocation();
  return <output data-testid="current-path">{location.pathname}</output>;
}
const renderCatalog = (user = { email: 'reader@example.com' }) => {
  useAuth.mockReturnValue({ user });
  return render(
    <MemoryRouter>
      <CheckoutProvider>
        <Catalog />
      </CheckoutProvider>
    </MemoryRouter>,
  );
};
const renderCart = () => {
  useAuth.mockReturnValue({ user: { email: 'reader@example.com' } });
  return render(
    <MemoryRouter>
      <CheckoutProvider>
        <Cart />
      </CheckoutProvider>
    </MemoryRouter>,
  );
};

beforeEach(() => {
  jest.clearAllMocks();
  sessionStorage.clear();
  useAuth.mockReturnValue({ user: { email: 'reader@example.com' } });
  bookApi.list.mockResolvedValue(page());
  cartApi.get.mockResolvedValue(cartData());
  cartApi.addItem.mockResolvedValue(undefined);
  cartApi.updateItem.mockResolvedValue(undefined);
  cartApi.removeItem.mockResolvedValue(undefined);
  cartApi.clear.mockResolvedValue(undefined);
  orderApi.place.mockResolvedValue({ id: 7 });
});

afterEach(() => {
  cleanup();
  jest.restoreAllMocks();
});

describe('catalogue quantity and search interactions', () => {
  it('shows loading, empty and API error states', async () => {
    let resolveBooks;
    bookApi.list.mockReturnValue(
      new Promise((resolve) => {
        resolveBooks = resolve;
      }),
    );
    const view = renderCatalog(null);
    expect(screen.getByRole('status')).toHaveTextContent('Loading');
    resolveBooks(page([], 0, 0, 0));
    expect(await screen.findByText('No books are available.')).toBeInTheDocument();
    view.unmount();

    bookApi.list.mockRejectedValue(new Error('Catalogue unavailable'));
    renderCatalog(null);
    expect(await screen.findByRole('alert')).toHaveTextContent('Catalogue unavailable');
  });

  it('shows an existing cart quantity when the catalogue loads', async () => {
    cartApi.get.mockResolvedValue(cartData([cartItem(3)]));
    renderCatalog();
    expect(await screen.findByText('3', { selector: '.quantity span' })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Add to cart' })).not.toBeInTheDocument();
  });

  it('blocks catalogue cart changes after initial cart loading fails and allows refresh recovery', async () => {
    cartApi.get
      .mockRejectedValueOnce(new Error('Cart unavailable'))
      .mockResolvedValueOnce(cartData());
    renderCatalog();

    expect(await screen.findByRole('alert')).toHaveTextContent('Cart unavailable');
    expect(screen.getByRole('button', { name: 'Add to cart' })).toBeDisabled();
    await userEvent.click(screen.getByRole('button', { name: 'Refresh cart' }));
    await waitFor(() => expect(screen.getByRole('button', { name: 'Add to cart' })).toBeEnabled());
  });

  it('disables increases at the cart quantity limit', async () => {
    cartApi.get.mockResolvedValue(cartData([cartItem(99, 200)]));
    renderCatalog();
    expect(await screen.findByRole('button', { name: 'Increase Rust in Practice' })).toBeDisabled();
  });

  it('adds a book, increments and decrements the actual cart quantity, then removes it at one', async () => {
    let currentCart = cartData();
    cartApi.get.mockImplementation(async () => currentCart);
    cartApi.addItem.mockImplementation(async (id) => {
      currentCart = cartData([cartItem(1)]);
      expect(id).toBe(1);
    });
    cartApi.updateItem.mockImplementation(async (id, quantity) => {
      currentCart = cartData([cartItem(quantity)]);
    });
    cartApi.removeItem.mockImplementation(async () => {
      currentCart = cartData();
    });
    renderCatalog();

    await userEvent.click(await screen.findByRole('button', { name: 'Add to cart' }));
    expect(await screen.findByText('1', { selector: '.quantity span' })).toBeTruthy();
    await userEvent.click(screen.getByRole('button', { name: 'Increase Rust in Practice' }));
    expect(cartApi.updateItem).toHaveBeenCalledWith(1, 2);
    expect(await screen.findByText('2', { selector: '.quantity span' })).toBeTruthy();
    await userEvent.click(screen.getByRole('button', { name: 'Decrease Rust in Practice' }));
    expect(cartApi.updateItem).toHaveBeenLastCalledWith(1, 1);
    await userEvent.click(screen.getByRole('button', { name: 'Decrease Rust in Practice' }));
    expect(cartApi.removeItem).toHaveBeenCalledWith(1);
    expect(await screen.findByRole('button', { name: 'Add to cart' })).toBeTruthy();
  });

  it('keeps catalogue content mounted during quantity mutation and cart refresh', async () => {
    let resolveUpdate;
    let resolveRefresh;
    let reads = 0;
    cartApi.get.mockImplementation(() => {
      reads += 1;
      if (reads === 1) return Promise.resolve(cartData([cartItem(1)], 'catalog-before'));
      return new Promise((resolve) => {
        resolveRefresh = () => resolve(cartData([cartItem(2)], 'catalog-after'));
      });
    });
    cartApi.updateItem.mockImplementation(
      () =>
        new Promise((resolve) => {
          resolveUpdate = resolve;
        }),
    );
    renderCatalog();

    await userEvent.click(await screen.findByRole('button', { name: 'Increase Rust in Practice' }));
    expect(screen.getByRole('heading', { name: 'Explore the bookstore' })).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: book.title })).toBeInTheDocument();
    expect(bookApi.list).toHaveBeenCalledTimes(1);

    await act(async () => resolveUpdate());
    await waitFor(() => expect(resolveRefresh).toBeDefined());
    expect(screen.getByRole('heading', { name: book.title })).toBeInTheDocument();
    expect(screen.queryByRole('status')).not.toBeInTheDocument();
    expect(bookApi.list).toHaveBeenCalledTimes(1);

    await act(async () => resolveRefresh());
    expect(await screen.findByText('2', { selector: '.quantity span' })).toBeInTheDocument();
    expect(bookApi.list).toHaveBeenCalledTimes(1);
  });

  it('uses cart stock limits and leaves the displayed quantity unchanged after an API failure', async () => {
    let currentCart = cartData([cartItem(2, 2)]);
    cartApi.get.mockImplementation(async () => currentCart);
    cartApi.updateItem.mockRejectedValue(new Error('Quantity update failed'));
    renderCatalog();

    const plus = await screen.findByRole('button', { name: 'Increase Rust in Practice' });
    expect(plus.disabled).toBe(true);
    const minus = screen.getByRole('button', { name: 'Decrease Rust in Practice' });
    await userEvent.click(minus);
    expect(cartApi.updateItem).toHaveBeenCalledWith(1, 1);
    expect((await screen.findByRole('alert')).textContent).toContain('Quantity update failed');
    expect(screen.getByText('2', { selector: '.quantity span' })).toBeTruthy();
  });

  it('sends server search requests, resets to page zero, and displays backend result counts', async () => {
    bookApi.list.mockImplementation(async (requestedPage, _size, search) =>
      search
        ? page([{ ...book, title: 'Rust result' }], 0, 1, 1)
        : page([book], requestedPage, 3, 17),
    );
    renderCatalog(null);
    expect(await screen.findByText('17 books')).toBeTruthy();
    await userEvent.click(screen.getByRole('button', { name: 'Next' }));
    await waitFor(() =>
      expect(bookApi.list).toHaveBeenLastCalledWith(1, 8, '', expect.any(AbortSignal)),
    );

    await userEvent.type(screen.getByRole('searchbox', { name: 'Search books' }), 'rust');
    await waitFor(() =>
      expect(bookApi.list).toHaveBeenLastCalledWith(0, 8, 'rust', expect.any(AbortSignal)),
    );
    expect(await screen.findByText('1 result')).toBeTruthy();
    expect(screen.getByText('Rust result')).toBeTruthy();
  });

  it('keeps the catalogue and focus while debouncing and awaiting the last query', async () => {
    renderCatalog(null);
    const title = await screen.findByText(book.title);
    const input = screen.getByRole('searchbox');
    input.focus();
    let finish;
    bookApi.list.mockReturnValueOnce(
      new Promise((resolve) => {
        finish = resolve;
      }),
    );
    jest.useFakeTimers();
    try {
      fireEvent.change(input, { target: { value: 'cl' } });
      act(() => jest.advanceTimersByTime(200));
      fireEvent.change(input, { target: { value: 'clean' } });
      act(() => jest.advanceTimersByTime(299));
      expect(bookApi.list).toHaveBeenCalledTimes(1);
      expect(title).toBeInTheDocument();
      act(() => jest.advanceTimersByTime(1));
      expect(bookApi.list).toHaveBeenCalledTimes(2);
      expect(bookApi.list).toHaveBeenLastCalledWith(0, 8, 'clean', expect.any(AbortSignal));
      expect(title).toBeInTheDocument();
      expect(screen.queryByRole('status')).toBeNull();
      expect(input).toHaveFocus();
      await act(async () => finish(page([{ ...book, title: 'Clean Code' }])));
      expect(screen.getByText('Clean Code')).toBeInTheDocument();
      expect(input).toHaveFocus();
    } finally {
      jest.useRealTimers();
    }
  });

  it('ignores an outdated search response after a newer query was entered', async () => {
    let resolveInitial;
    let resolveSearch;
    bookApi.list.mockImplementation(
      (_page, _size, search) =>
        new Promise((resolve) => {
          if (search) resolveSearch = resolve;
          else resolveInitial = resolve;
        }),
    );
    renderCatalog(null);
    fireEvent.change(screen.getByRole('searchbox', { name: 'Search books' }), {
      target: { value: 'new' },
    });
    await waitFor(() => expect(resolveSearch).toBeDefined());
    resolveSearch(page([{ ...book, title: 'New result' }], 0, 1, 1));
    expect(await screen.findByText('New result')).toBeTruthy();
    resolveInitial(page([{ ...book, title: 'Old result' }], 0, 1, 1));
    await waitFor(() => expect(screen.queryByText('Old result')).toBeNull());
    expect(screen.getByText('New result')).toBeTruthy();
  });
});

describe('cart quantity and checkout interactions', () => {
  it('shows the delete icon at quantity one and displays the empty state after removal', async () => {
    let currentCart = cartData([cartItem(1, 0)]);
    cartApi.get.mockImplementation(async () => currentCart);
    cartApi.removeItem.mockImplementation(async () => {
      currentCart = cartData();
    });
    renderCart();

    const remove = await screen.findByRole('button', { name: 'Remove Rust in Practice from cart' });
    expect(screen.queryByRole('button', { name: 'Remove', exact: true })).toBeNull();
    expect(screen.getByRole('button', { name: 'Increase Rust in Practice' }).disabled).toBe(true);
    await userEvent.click(remove);
    expect(cartApi.removeItem).toHaveBeenCalledWith(1);
    expect(await screen.findByRole('heading', { name: 'Your cart is empty' })).toBeTruthy();
  });

  it('renders the order summary and clears all cart items', async () => {
    let currentCart = cartData(
      [cartItem(2), { ...cartItem(1), bookId: 8, title: 'Other' }],
      'version-total',
    );
    cartApi.get.mockImplementation(async () => currentCart);
    cartApi.clear.mockImplementation(async () => {
      currentCart = cartData();
    });
    renderCart();
    expect(await screen.findByText('Items (3)')).toBeInTheDocument();
    expect(screen.getByText('60.00', { exact: false })).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Clear cart' }));
    expect(cartApi.clear).toHaveBeenCalledTimes(1);
    expect(await screen.findByRole('heading', { name: 'Your cart is empty' })).toBeInTheDocument();
  });

  it('updates cart quantity and refreshes the displayed subtotal', async () => {
    let currentCart = cartData([cartItem(2)], 'version-before');
    cartApi.get.mockImplementation(async () => currentCart);
    cartApi.updateItem.mockImplementation(async (_bookId, quantity) => {
      currentCart = cartData([cartItem(quantity)], `version-${quantity}`);
    });
    renderCart();

    await userEvent.click(await screen.findByRole('button', { name: 'Increase Rust in Practice' }));
    expect(cartApi.updateItem).toHaveBeenLastCalledWith(1, 3);
    expect(await screen.findByText('3', { selector: '.quantity span' })).toBeInTheDocument();
    expect(screen.getAllByText('₹60.00')).toHaveLength(2);
    await userEvent.click(screen.getByRole('button', { name: 'Decrease Rust in Practice' }));
    expect(cartApi.updateItem).toHaveBeenLastCalledWith(1, 2);
    expect(await screen.findByText('2', { selector: '.quantity span' })).toBeInTheDocument();
    expect(screen.getAllByText('₹40.00')).toHaveLength(2);
  });

  it('keeps cart summary and items visible while a quantity update is pending', async () => {
    let currentCart = cartData([cartItem(2)]);
    let resolveUpdate;
    cartApi.get.mockImplementation(async () => currentCart);
    cartApi.updateItem.mockImplementation(
      () =>
        new Promise((resolve) => {
          resolveUpdate = () => {
            currentCart = cartData([cartItem(3)]);
            resolve();
          };
        }),
    );
    renderCart();

    await userEvent.click(await screen.findByRole('button', { name: 'Increase Rust in Practice' }));
    expect(screen.getByRole('heading', { name: 'Items (2)' })).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: 'Order summary' })).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: book.title })).toBeInTheDocument();
    expect(screen.queryByRole('status')).not.toBeInTheDocument();

    await act(async () => resolveUpdate());
    expect(await screen.findByText('3', { selector: '.quantity span' })).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: 'Order summary' })).toBeInTheDocument();
  });

  it('disables checkout until a quantity update and its cart refresh finish', async () => {
    let resolveUpdate;
    let resolveRefresh;
    let reads = 0;
    cartApi.get.mockImplementation(() => {
      reads += 1;
      if (reads === 1) return Promise.resolve(cartData([cartItem(1)], 'before'));
      return new Promise((resolve) => {
        resolveRefresh = () => resolve(cartData([cartItem(2)], 'after'));
      });
    });
    cartApi.updateItem.mockImplementation(
      () =>
        new Promise((resolve) => {
          resolveUpdate = resolve;
        }),
    );
    renderCart();

    const placeOrder = await screen.findByRole('button', { name: 'Proceed to payment' });
    await userEvent.click(await screen.findByRole('button', { name: 'Increase Rust in Practice' }));
    expect(screen.getByRole('button', { name: 'Proceed to payment' })).toBe(placeOrder);
    expect(placeOrder).toBeDisabled();
    expect(placeOrder).toHaveClass('checkout-button', 'cart-updating');
    expect(placeOrder).toHaveTextContent('Proceed to payment');
    expect(orderApi.place).not.toHaveBeenCalled();

    await act(async () => resolveUpdate());
    await waitFor(() => expect(resolveRefresh).toBeDefined());
    expect(screen.getByRole('button', { name: 'Proceed to payment' })).toBe(placeOrder);
    expect(placeOrder).toBeDisabled();
    expect(placeOrder).toHaveTextContent('Proceed to payment');
    expect(orderApi.place).not.toHaveBeenCalled();

    await act(async () => resolveRefresh());
    await waitFor(() => expect(placeOrder).toBeEnabled());
    expect(screen.getByRole('button', { name: 'Proceed to payment' })).toBe(placeOrder);
  });

  it('allows reducing an item even when its current quantity exceeds available stock', async () => {
    let currentCart = cartData([cartItem(4, 2)]);
    cartApi.get.mockImplementation(async () => currentCart);
    cartApi.updateItem.mockImplementation(async (_id, quantity) => {
      currentCart = cartData([cartItem(quantity, 2)]);
    });
    renderCart();
    expect(
      (await screen.findByRole('button', { name: 'Increase Rust in Practice' })).disabled,
    ).toBe(true);
    await userEvent.click(screen.getByRole('button', { name: 'Decrease Rust in Practice' }));
    expect(cartApi.updateItem).toHaveBeenCalledWith(1, 3);
    expect(await screen.findByText('3', { selector: '.quantity span' })).toBeTruthy();
  });

  it('refreshes cart details after a failed quantity update', async () => {
    let reads = 0;
    cartApi.get.mockImplementation(async () =>
      ++reads === 1 ? cartData([cartItem(2)]) : cartData([cartItem(1)], 'refreshed-version'),
    );
    cartApi.updateItem.mockRejectedValue(new Error('Update rejected'));
    renderCart();
    await userEvent.click(await screen.findByRole('button', { name: 'Decrease Rust in Practice' }));
    expect(await screen.findByRole('alert')).toBeTruthy();
    expect(await screen.findByText('1', { selector: '.quantity span' })).toBeTruthy();
    expect(cartApi.get).toHaveBeenCalledTimes(2);
  });

  it('prevents overlapping mutations for the same cart item', async () => {
    let currentCart = cartData([cartItem(2)]);
    let finishUpdate;
    cartApi.get.mockImplementation(async () => currentCart);
    cartApi.updateItem.mockImplementation(
      () =>
        new Promise((resolve) => {
          finishUpdate = () => {
            currentCart = cartData([cartItem(1)]);
            resolve();
          };
        }),
    );
    renderCart();
    const minus = await screen.findByRole('button', { name: 'Decrease Rust in Practice' });
    fireEvent.click(minus);
    fireEvent.click(minus);
    expect(cartApi.updateItem).toHaveBeenCalledTimes(1);
    finishUpdate();
    expect(
      await screen.findByRole('button', { name: 'Remove Rust in Practice from cart' }),
    ).toBeTruthy();
  });

  function renderPayment() {
    return render(
      <MemoryRouter>
        <CheckoutProvider>
          <Payment />
        </CheckoutProvider>
      </MemoryRouter>,
    );
  }

  function renderApp(path) {
    return render(
      <MemoryRouter initialEntries={[path]}>
        <CheckoutProvider>
          <App />
        </CheckoutProvider>
      </MemoryRouter>,
    );
  }

  const now = new Date();
  const currentExpiry =
    String(now.getMonth() + 1).padStart(2, '0') + '/' + String(now.getFullYear()).slice(-2);
  function enter(label, value) {
    fireEvent.change(screen.getByLabelText(label), { target: { value } });
  }
  function fillDemo(method) {
    if (method === 'UPI') return enter('UPI ID', 'demo@upi');
    enter('Cardholder name', 'Demo User');
    enter('Card number', '4111111111111111');
    enter('Expiry date (MM/YY)', currentExpiry);
    enter('CVV', '123');
  }

  it('validates dummy fields and clears them when switching methods', async () => {
    cartApi.get.mockResolvedValue(cartData([cartItem()]));
    renderPayment();
    await userEvent.click(await screen.findByLabelText('Credit Card'));
    const button = screen.getByText('Pay Now');
    expect(button).toBeDisabled();
    expect(screen.getByLabelText('CVV')).toHaveAttribute('type', 'password');
    expect(screen.queryByLabelText('UPI ID')).toBeNull();
    fireEvent.blur(screen.getByLabelText('Cardholder name'));
    expect(screen.getByText('Enter a test cardholder name.')).toBeVisible();
    fillDemo('Credit Card');
    expect(button).toBeEnabled();
    for (const [label, value] of [
      ['Cardholder name', '  '],
      ['Card number', '411111111111111a'],
      ['Card number', '123'],
      ['CVV', '1ab'],
      ['CVV', '1234'],
      ['Expiry date (MM/YY)', '13/99'],
      ['Expiry date (MM/YY)', '01/00'],
      ['Expiry date (MM/YY)', '1/99'],
    ]) {
      enter(label, value);
      const input = screen.getByLabelText(label);
      fireEvent.blur(input);
      expect(input).toHaveAttribute('aria-invalid', 'true');
      expect(input).toHaveAccessibleDescription();
      expect(button).toBeDisabled();
      fillDemo('Credit Card');
    }
    await userEvent.click(screen.getByLabelText('Debit Card'));
    for (const label of ['Cardholder name', 'Card number', 'Expiry date (MM/YY)', 'CVV'])
      expect(screen.getByLabelText(label)).toHaveValue('');
    await userEvent.click(screen.getByLabelText('UPI'));
    expect(screen.queryByLabelText('Card number')).toBeNull();
    expect(screen.queryByLabelText('CVV')).toBeNull();
    for (const value of ['demo', '@upi', 'demo@', 'a b@upi', 'a@@upi']) {
      enter('UPI ID', value);
      fireEvent.blur(screen.getByLabelText('UPI ID'));
      expect(screen.getByText('Use a test ID like demo@upi.')).toBeVisible();
      expect(screen.getByText('Pay Now')).toBeDisabled();
    }
    fillDemo('UPI');
    await userEvent.click(screen.getByLabelText('Credit Card'));
    await userEvent.click(screen.getByLabelText('UPI'));
    expect(screen.getByLabelText('UPI ID')).toHaveValue('');
    expect(orderApi.place).not.toHaveBeenCalled();
  });

  it.each([
    ['Credit Card', 'CREDIT_CARD'],
    ['UPI', 'UPI'],
  ])('keeps %s test values out of saved attempts and retries', async (label, method) => {
    cartApi.get.mockResolvedValue(cartData([cartItem()]));
    orderApi.place.mockRejectedValueOnce(new Error('Offline'));
    const writes = jest.spyOn(Storage.prototype, 'setItem');
    const view = renderPayment();
    await userEvent.click(await screen.findByLabelText(label));
    fillDemo(label);
    await userEvent.click(screen.getByText('Pay Now'));
    await screen.findByText('Retry checkout');
    const attempt = {
      key: expect.any(String),
      body: { cartVersion: 'cart-v1', paymentMethod: method },
    };
    expect(orderApi.place).toHaveBeenCalledWith(attempt);
    expect(writes).toHaveBeenCalledTimes(1);
    expect(JSON.parse(writes.mock.calls[0][1])).toEqual(attempt);
    view.unmount();
    renderPayment();
    const retry = await screen.findByText('Retry checkout');
    expect(screen.queryByLabelText('UPI ID')).toBeNull();
    expect(screen.queryByLabelText('Card number')).toBeNull();
    await userEvent.click(retry);
    expect(orderApi.place.mock.calls[1]).toEqual(orderApi.place.mock.calls[0]);
  });

  async function pay() {
    await userEvent.click(await screen.findByLabelText('UPI'));
    fillDemo('UPI');
    await userEvent.click(screen.getByRole('button', { name: 'Pay Now' }));
  }

  it('reloads the cart if payment completes after navigating back', async () => {
    let finish;
    cartApi.get.mockResolvedValue(cartData([cartItem()]));
    orderApi.place.mockImplementationOnce(
      () =>
        new Promise((resolve) => {
          finish = resolve;
        }),
    );
    renderApp('/payment');
    await pay();
    await userEvent.click(screen.getByText('Back to cart'));
    expect(await screen.findByText('Resume payment')).toBeDisabled();
    cartApi.get.mockResolvedValue(cartData());
    await act(async () => finish({ id: 8 }));
    expect(await screen.findByText('Your cart is empty')).toBeInTheDocument();
    expect(orderApi.place).toHaveBeenCalledTimes(1);
  });

  it('protects payment and prevents paying an empty cart', async () => {
    useAuth.mockReturnValue({ user: null });
    const view = renderApp('/payment');
    expect(await screen.findByRole('heading', { name: /sign in/i })).toBeInTheDocument();
    expect(cartApi.get).not.toHaveBeenCalled();
    view.unmount();
    useAuth.mockReturnValue({ user: { email: 'reader@example.com' } });
    renderPayment();
    expect(await screen.findByText('Your cart is empty')).toBeInTheDocument();
    expect(screen.queryByText('Pay Now')).toBeNull();
  });

  it('requires review if the payment page loads a different cart', async () => {
    cartApi.get
      .mockResolvedValueOnce(cartData([cartItem()]))
      .mockResolvedValue(cartData([cartItem(2)], 'updated'));
    renderApp('/cart');
    await userEvent.click(await screen.findByText('Proceed to payment'));
    await userEvent.click(await screen.findByLabelText('Debit Card'));
    fillDemo('Debit Card');
    expect(screen.getByText('Pay Now')).toBeDisabled();
    await userEvent.click(screen.getByText('I confirm this updated summary'));
    expect(screen.getByText('Pay Now')).toBeEnabled();
    expect(orderApi.place).not.toHaveBeenCalled();
  });

  it('recovers from an older attempt without choosing a method', async () => {
    sessionStorage.setItem(
      'bookstore.checkout.reader%40example.com',
      JSON.stringify({ key: 'old', body: { cartVersion: 'v1' } }),
    );
    cartApi.get.mockResolvedValue(cartData([cartItem()]));
    renderPayment();
    await userEvent.click(await screen.findByText('Discard old attempt'));
    expect(await screen.findByText('Pay Now')).toBeDisabled();
    expect(orderApi.place).not.toHaveBeenCalled();
  });

  it.each([
    ['Credit Card', 'CREDIT_CARD'],
    ['Debit Card', 'DEBIT_CARD'],
    ['UPI', 'UPI'],
  ])('pays by %s and retains the receipt after cancellation', async (label, method) => {
    const order = {
      id: 72,
      status: 'PLACED',
      items: [],
      totalAmount: 20,
      createdAt: '2026-12-01T12:00:00Z',
      payment: {
        transactionId: 'server-id',
        method,
        status: 'SUCCESS',
        amount: 20,
        paidAt: '2026-12-01T12:00:00Z',
      },
    };
    const cancelled = { ...order, status: 'CANCELLED' };
    cartApi.get.mockResolvedValue(cartData([cartItem()]));
    orderApi.place.mockResolvedValue(order);
    orderApi.get.mockResolvedValue(order);
    orderApi.cancel.mockResolvedValue(cancelled);
    orderApi.list.mockResolvedValue(page([cancelled]));
    jest.spyOn(window, 'confirm').mockReturnValue(true);
    renderApp('/cart');
    await userEvent.click(await screen.findByText('Proceed to payment'));
    expect(await screen.findByText('Pay Now')).toBeDisabled();
    expect(screen.getAllByRole('radio')).toHaveLength(3);
    expect(screen.getAllByText(/20.00/).length).toBeGreaterThan(0);
    expect(orderApi.place).not.toHaveBeenCalled();
    await userEvent.click(screen.getByLabelText(label));
    fillDemo(label);
    await userEvent.click(screen.getByText('Pay Now'));
    expect(await screen.findByText(/Payment successful/)).toBeInTheDocument();
    expect(orderApi.place).toHaveBeenCalledWith({
      key: expect.any(String),
      body: { cartVersion: 'cart-v1', paymentMethod: method },
    });
    expect(screen.getByText('Order #72')).toBeInTheDocument();
    expect(screen.getByText(/server-id/)).toBeInTheDocument();
    await userEvent.click(screen.getByText('Cancel order'));
    expect(await screen.findByText(/has been cancelled/)).toBeInTheDocument();
    expect(screen.getByText(/server-id/)).toBeInTheDocument();
    await userEvent.click(screen.getByText(/All orders/));
    expect(await screen.findByText(/server-id/)).toBeInTheDocument();
    expect(screen.getByText(/SUCCESS/)).toBeInTheDocument();
    expect(screen.getByText(new RegExp(label))).toBeInTheDocument();
  });

  it('blocks duplicate checkout submissions', async () => {
    let releaseOrder;
    cartApi.get.mockResolvedValue(cartData([cartItem(1)], 'version-one'));
    orderApi.place.mockImplementation(
      () =>
        new Promise((resolve) => {
          releaseOrder = resolve;
        }),
    );
    jest.spyOn(globalThis.crypto, 'randomUUID').mockReturnValue('one-key');
    render(
      <MemoryRouter>
        <CheckoutProvider>
          <Payment />
          <CurrentPath />
        </CheckoutProvider>
      </MemoryRouter>,
    );
    await userEvent.click(await screen.findByLabelText('UPI'));
    fillDemo('UPI');
    const placeOrder = await screen.findByRole('button', { name: 'Pay Now' });
    fireEvent.click(placeOrder);
    fireEvent.click(placeOrder);
    await waitFor(() => expect(orderApi.place).toHaveBeenCalledTimes(1));
    expect(await screen.findByRole('button', { name: 'Processing...' })).toBe(placeOrder);
    expect(orderApi.place.mock.calls[0][0]).toEqual({
      key: 'one-key',
      body: { paymentMethod: 'UPI', cartVersion: 'version-one' },
    });
    await act(async () => releaseOrder({ id: 9 }));
    expect(screen.getByTestId('current-path')).toHaveTextContent('/orders/9');
  });

  it('sends the current cartVersion and will not check out while cart totals are stale', async () => {
    let cartReads = 0;
    cartApi.get.mockImplementation(async () => {
      if (++cartReads === 1) return cartData([cartItem(2)], 'displayed-version');
      throw new Error('Cart refresh unavailable');
    });
    cartApi.updateItem.mockRejectedValue(new Error('Quantity update failed'));
    renderCart();

    await userEvent.click(await screen.findByRole('button', { name: 'Decrease Rust in Practice' }));
    expect(await screen.findByRole('alert')).toHaveTextContent('Cart refresh unavailable');
    expect(screen.getByRole('button', { name: 'Proceed to payment' })).toBeDisabled();
    expect(orderApi.place).not.toHaveBeenCalled();
  });

  it('retains the same checkout key and cartVersion through a retry and component remount', async () => {
    cartApi.get.mockResolvedValue(cartData([cartItem(1)], 'version-stable'));
    orderApi.place
      .mockRejectedValueOnce(new Error('Cannot reach the bookstore server.'))
      .mockResolvedValueOnce({ id: 11 });
    jest.spyOn(globalThis.crypto, 'randomUUID').mockReturnValue('retained-key');
    const view = renderPayment();
    await pay();
    expect((await screen.findByRole('alert')).textContent).toContain(
      'Cannot reach the bookstore server.',
    );
    const firstAttempt = orderApi.place.mock.calls[0][0];
    expect(screen.getByRole('button', { name: 'Retry checkout' })).toBeTruthy();
    expect(screen.getByLabelText('Credit Card')).toBeDisabled();
    view.unmount();
    const cartView = renderCart();
    expect(await screen.findByRole('button', { name: 'Increase Rust in Practice' })).toBeDisabled();
    cartView.unmount();
    cartApi.get.mockResolvedValue(cartData());

    renderPayment();
    await userEvent.click(await screen.findByRole('button', { name: 'Retry checkout' }));
    await waitFor(() => expect(orderApi.place).toHaveBeenCalledTimes(2));
    expect(orderApi.place.mock.calls[1][0]).toEqual(firstAttempt);
  });

  it('retains the exact request after a retryable server error', async () => {
    cartApi.get.mockResolvedValue(cartData([cartItem(1)], 'server-retry-version'));
    orderApi.place
      .mockRejectedValueOnce(Object.assign(new Error('Temporarily unavailable'), { status: 503 }))
      .mockResolvedValueOnce({ id: 13 });
    jest.spyOn(globalThis.crypto, 'randomUUID').mockReturnValue('server-retry-key');
    renderPayment();
    await pay();
    await screen.findByRole('alert');
    const originalRequest = orderApi.place.mock.calls[0][0];
    await userEvent.click(screen.getByRole('button', { name: 'Retry checkout' }));
    await waitFor(() => expect(orderApi.place).toHaveBeenCalledTimes(2));
    expect(orderApi.place.mock.calls[1][0]).toEqual(originalRequest);
  });

  it('blocks catalogue cart changes during an unresolved checkout and links back to retry it', async () => {
    cartApi.get.mockResolvedValue(cartData([cartItem(1)], 'retry-version'));
    orderApi.place.mockRejectedValue(new Error('Network unavailable'));
    jest.spyOn(globalThis.crypto, 'randomUUID').mockReturnValue('same-retry-key');
    useAuth.mockReturnValue({ user: { email: 'reader@example.com' } });
    render(
      <MemoryRouter initialEntries={['/payment']}>
        <CheckoutProvider>
          <Routes>
            <Route path="/payment" element={<Payment />} />
            <Route path="/cart" element={<Cart />} />
            <Route path="/" element={<Catalog />} />
          </Routes>
        </CheckoutProvider>
      </MemoryRouter>,
    );

    await pay();
    expect(await screen.findByRole('button', { name: 'Retry checkout' })).toBeInTheDocument();
    const originalRequest = orderApi.place.mock.calls[0][0];
    await userEvent.click(screen.getByRole('link', { name: 'Continue shopping' }));

    expect(await screen.findByRole('status')).toHaveTextContent('checkout request is unresolved');
    expect(screen.getByRole('button', { name: 'Increase Rust in Practice' })).toBeDisabled();
    const returnLink = screen.getByRole('link', { name: /Return to your cart to retry/ });
    expect(returnLink).toHaveAttribute('href', '/cart');
    await userEvent.click(returnLink);
    await userEvent.click(await screen.findByRole('button', { name: 'Resume payment' }));
    await userEvent.click(await screen.findByRole('button', { name: 'Retry checkout' }));
    await waitFor(() => expect(orderApi.place).toHaveBeenCalledTimes(2));
    expect(orderApi.place.mock.calls[1][0]).toEqual(originalRequest);
  });

  it('refreshes on price conflict and requires confirmation before a new checkout attempt', async () => {
    let cartReads = 0;
    cartApi.get.mockImplementation(async () =>
      ++cartReads === 1
        ? cartData([cartItem(1)], 'old-version')
        : cartData([cartItem(1, 3)], 'new-version'),
    );
    orderApi.place
      .mockRejectedValueOnce(Object.assign(new Error('Prices changed'), { status: 409 }))
      .mockResolvedValueOnce({ id: 12 });
    jest
      .spyOn(globalThis.crypto, 'randomUUID')
      .mockReturnValueOnce('old-key')
      .mockReturnValueOnce('new-key');
    renderPayment();

    await pay();
    await userEvent.click(
      await screen.findByRole('button', { name: 'I confirm this updated summary' }),
    );
    expect(screen.queryByRole('alert')).toBeNull();
    const confirmationKey = 'bookstore.checkout.confirmation.reader%40example.com';
    expect(sessionStorage.getItem(confirmationKey)).not.toBeNull();
    fillDemo('UPI');
    await userEvent.click(screen.getByRole('button', { name: 'Pay Now' }));
    await waitFor(() => expect(orderApi.place).toHaveBeenCalledTimes(2));
    expect(orderApi.place.mock.calls[0][0]).toEqual({
      key: 'old-key',
      body: { paymentMethod: 'UPI', cartVersion: 'old-version' },
    });
    expect(orderApi.place.mock.calls[1][0]).toEqual({
      key: 'new-key',
      body: { paymentMethod: 'UPI', cartVersion: 'new-version' },
    });
    await waitFor(() => expect(sessionStorage.getItem(confirmationKey)).toBeNull());
  });

  it('keeps conflict confirmation required after leaving and returning to the cart', async () => {
    let reads = 0;
    cartApi.get.mockImplementation(async () =>
      ++reads === 1
        ? cartData([cartItem(1)], 'before-conflict')
        : cartData([cartItem(1)], 'after-conflict'),
    );
    orderApi.place.mockRejectedValue(Object.assign(new Error('Prices changed'), { status: 409 }));
    jest.spyOn(globalThis.crypto, 'randomUUID').mockReturnValue('conflicted-key');
    useAuth.mockReturnValue({ user: { email: 'reader@example.com' } });
    render(
      <MemoryRouter initialEntries={['/payment']}>
        <CheckoutProvider>
          <Routes>
            <Route path="/payment" element={<Payment />} />
            <Route path="/cart" element={<Cart />} />
            <Route path="/" element={<Catalog />} />
          </Routes>
        </CheckoutProvider>
      </MemoryRouter>,
    );

    await pay();
    expect(
      await screen.findByRole('button', { name: 'I confirm this updated summary' }),
    ).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Pay Now' })).toBeDisabled();
    await userEvent.click(screen.getByRole('link', { name: 'Continue shopping' }));
    await userEvent.click(await screen.findByRole('link', { name: 'Return to your cart' }));

    expect(
      await screen.findByRole('button', { name: 'I confirm this updated summary' }),
    ).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Proceed to payment' })).toBeDisabled();
    expect(orderApi.place).toHaveBeenCalledTimes(1);
    await userEvent.click(screen.getByRole('button', { name: 'I confirm this updated summary' }));
    expect(screen.getByRole('button', { name: 'Proceed to payment' })).toBeEnabled();
  });

  it('requires confirmation again when cart details change after confirmation', async () => {
    let currentCart = cartData([cartItem(1)], 'before-conflict');
    cartApi.get.mockImplementation(async () => currentCart);
    cartApi.updateItem.mockImplementation(async (_bookId, quantity) => {
      currentCart = cartData([cartItem(quantity)], 'changed-after-confirmation');
    });
    orderApi.place.mockImplementationOnce(async () => {
      currentCart = cartData([cartItem(1)], 'refreshed-conflict');
      throw Object.assign(new Error('Prices changed'), { status: 409 });
    });
    jest.spyOn(globalThis.crypto, 'randomUUID').mockReturnValue('conflict-version-key');
    renderApp('/payment');

    await pay();
    await userEvent.click(
      await screen.findByRole('button', { name: 'I confirm this updated summary' }),
    );
    await userEvent.click(screen.getByRole('link', { name: 'Back to cart' }));
    await userEvent.click(await screen.findByRole('button', { name: 'Increase Rust in Practice' }));

    expect(
      await screen.findByRole('button', { name: 'I confirm this updated summary' }),
    ).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Proceed to payment' })).toBeDisabled();
    expect(orderApi.place).toHaveBeenCalledTimes(1);
  });

  it('blocks checkout when conflict cart refresh fails and offers refresh recovery', async () => {
    let cartReads = 0;
    cartApi.get.mockImplementation(async () => {
      cartReads += 1;
      if (cartReads === 2) throw new Error('Cart unavailable');
      return cartData([cartItem(1)], 'version-one');
    });
    orderApi.place.mockRejectedValue(Object.assign(new Error('Prices changed'), { status: 409 }));
    jest.spyOn(globalThis.crypto, 'randomUUID').mockReturnValue('conflict-key');
    renderPayment();
    await pay();
    expect((await screen.findByRole('alert')).textContent).toContain(
      'Cart refresh failed: Cart unavailable',
    );
    expect(screen.getByRole('button', { name: 'Refresh cart to continue' })).toBeTruthy();
    expect(screen.queryByRole('button', { name: 'Pay Now' })).toBeNull();
    await userEvent.click(screen.getByRole('button', { name: 'Refresh cart to continue' }));
    expect(
      await screen.findByRole('button', { name: 'I confirm this updated summary' }),
    ).toBeTruthy();
    expect(orderApi.place).toHaveBeenCalledTimes(1);
  });
});
