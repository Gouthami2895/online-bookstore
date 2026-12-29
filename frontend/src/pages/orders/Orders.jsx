import PaymentDetails from './PaymentDetails.jsx';
import { Link } from 'react-router-dom';
import Empty from '../../components/common/Empty.jsx';
import ErrorMessage from '../../components/common/ErrorMessage.jsx';
import Loading from '../../components/common/Loading.jsx';
import Pagination from '../../components/common/Pagination.jsx';
import StatusBadge from '../../components/common/StatusBadge.jsx';
import useOrders from '../../hooks/useOrders.js';
import { formatDateTime } from '../../utils/date.js';
import { formatCurrency } from '../../utils/currency.js';

export default function Orders() {
  const { orders, setPage, pagination, loading, error } = useOrders();

  return (
    <>
      <section className="intro">
        <div>
          <h1>Your orders</h1>
          <p>Track and review your purchases.</p>
        </div>
        <Link to="/">Browse books</Link>
      </section>
      <ErrorMessage error={error} />
      {loading ? (
        <Loading />
      ) : !orders.length && !error ? (
        <Empty title="No orders yet">Your placed orders will appear here.</Empty>
      ) : (
        <>
          <div className="order-list">
            {orders.map((order) => (
              <article className="panel order-row" key={order.id}>
                <div>
                  <h2>Order #{order.id}</h2>
                  <p className="muted">{formatDateTime(order.createdAt)}</p>
                  <PaymentDetails payment={order.payment} />
                </div>
                <StatusBadge status={order.status} />
                <strong>{formatCurrency(order.totalAmount)}</strong>
                <Link className="button secondary" to={`/orders/${order.id}`}>
                  View details
                </Link>
              </article>
            ))}
          </div>
          <Pagination
            page={pagination}
            onPageChange={setPage}
            disabled={loading}
            label="Order pages"
          />
        </>
      )}
    </>
  );
}
