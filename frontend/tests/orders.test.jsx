import { afterEach, beforeEach, describe, expect, it, jest } from '@jest/globals';
import { cleanup, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { orderApi } from '../src/api/orderApi.js';
import OrderDetail from '../src/pages/orders/OrderDetail.jsx';
import Orders from '../src/pages/orders/Orders.jsx';

jest.mock('../src/api/orderApi.js', () => ({
  orderApi: {
    list: jest.fn(),
    get: jest.fn(),
    cancel: jest.fn(),
    place: jest.fn(),
  },
}));

const order = {
  id: 4,
  status: 'PLACED',
  totalAmount: 40,
  createdAt: '2026-12-25T10:00:00Z',
  items: [{ bookId: 2, title: 'Java Basics', quantity: 2, unitPrice: 20, subtotal: 40 }],
};

function pagedOrders(content, number = 0, totalPages = 1) {
  return {
    content,
    number,
    size: 8,
    totalElements: content.length,
    totalPages,
    first: number === 0,
    last: number === totalPages - 1,
    empty: content.length === 0,
  };
}

function renderOrderDetail() {
  return render(
    <MemoryRouter initialEntries={['/orders/4']}>
      <Routes>
        <Route path="/orders/:id" element={<OrderDetail />} />
      </Routes>
    </MemoryRouter>,
  );
}

beforeEach(() => {
  jest.clearAllMocks();
  orderApi.list.mockResolvedValue(pagedOrders([order]));
  orderApi.get.mockResolvedValue(order);
  orderApi.cancel.mockResolvedValue({ ...order, status: 'CANCELLED' });
});

afterEach(() => {
  cleanup();
  jest.restoreAllMocks();
});

describe('order history and details', () => {
  it('loads paginated order history and requests the next page', async () => {
    orderApi.list.mockImplementation(async (page) =>
      page === 0 ? pagedOrders([order], 0, 2) : pagedOrders([{ ...order, id: 3 }], 1, 2),
    );
    render(
      <MemoryRouter>
        <Orders />
      </MemoryRouter>,
    );

    expect(await screen.findByRole('heading', { name: 'Order #4' })).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Next' }));
    await waitFor(() =>
      expect(orderApi.list).toHaveBeenLastCalledWith(1, 8, expect.any(AbortSignal)),
    );
    expect(await screen.findByRole('heading', { name: 'Order #3' })).toBeInTheDocument();
  });

  it('shows loading while order history is pending', async () => {
    let resolveOrders;
    orderApi.list.mockReturnValue(
      new Promise((resolve) => {
        resolveOrders = resolve;
      }),
    );
    render(
      <MemoryRouter>
        <Orders />
      </MemoryRouter>,
    );
    expect(screen.getByRole('status')).toHaveTextContent('Loading');
    resolveOrders(pagedOrders([]));
    expect(await screen.findByRole('heading', { name: 'No orders yet' })).toBeInTheDocument();
  });

  it('shows order history errors and an empty state', async () => {
    orderApi.list.mockRejectedValueOnce(new Error('Orders unavailable'));
    const view = render(
      <MemoryRouter>
        <Orders />
      </MemoryRouter>,
    );
    expect(await screen.findByRole('alert')).toHaveTextContent('Orders unavailable');
    view.unmount();

    orderApi.list.mockResolvedValue(pagedOrders([]));
    render(
      <MemoryRouter>
        <Orders />
      </MemoryRouter>,
    );
    expect(await screen.findByRole('heading', { name: 'No orders yet' })).toBeInTheDocument();
  });

  it('renders order detail and updates the status after successful cancellation', async () => {
    jest.spyOn(window, 'confirm').mockReturnValue(true);
    renderOrderDetail();

    expect(await screen.findByRole('heading', { name: 'Java Basics' })).toBeInTheDocument();
    expect(screen.getAllByText('₹40.00')).toHaveLength(2);
    await userEvent.click(screen.getByRole('button', { name: 'Cancel order' }));

    expect(await screen.findByText('CANCELLED')).toBeInTheDocument();
    expect(orderApi.cancel).toHaveBeenCalledWith('4');
    expect(screen.queryByRole('button', { name: 'Cancel order' })).not.toBeInTheDocument();
  });

  it('keeps cancellation available and reports a rejected repeated cancellation', async () => {
    jest.spyOn(window, 'confirm').mockReturnValue(true);
    orderApi.cancel.mockRejectedValue(
      Object.assign(new Error('Order cannot be cancelled'), { status: 409 }),
    );
    renderOrderDetail();

    await userEvent.click(await screen.findByRole('button', { name: 'Cancel order' }));
    expect(await screen.findByRole('alert')).toHaveTextContent('Order cannot be cancelled');
    expect(screen.getByRole('button', { name: 'Cancel order' })).toBeInTheDocument();
  });

  it('shows errors when order details cannot be loaded', async () => {
    orderApi.get.mockRejectedValue(new Error('Order not found'));
    renderOrderDetail();
    expect(await screen.findByRole('alert')).toHaveTextContent('Order not found');
  });
});
