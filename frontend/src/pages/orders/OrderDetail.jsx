import PaymentDetails from './PaymentDetails.jsx';
import { useEffect, useRef, useState } from 'react';
import { Link, useLocation, useParams } from 'react-router-dom';
import { orderApi } from '../../api/orderApi.js';
import ErrorMessage from '../../components/common/ErrorMessage.jsx';
import Loading from '../../components/common/Loading.jsx';
import StatusBadge from '../../components/common/StatusBadge.jsx';
import { ORDER_STATUS } from '../../constants/orderStatus.js';
import { formatCurrency } from '../../utils/currency.js';
import { formatDateTime } from '../../utils/date.js';

export default function OrderDetail() {
  const { id } = useParams();
  return <OrderDetails key={id} id={id} />;
}

function OrderDetails({ id }) {
  const location = useLocation();
  const [order, setOrder] = useState(null);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const cancelLock = useRef(false);

  useEffect(() => {
    const controller = new AbortController();
    orderApi
      .get(id, controller.signal)
      .then((result) => {
        if (!controller.signal.aborted) setOrder(result);
      })
      .catch((requestError) => {
        if (requestError.name !== 'AbortError' && !controller.signal.aborted) {
          setError(requestError);
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false);
      });

    return () => controller.abort();
  }, [id]);

  async function cancel() {
    if (cancelLock.current || !window.confirm('Cancel this order?')) return;
    cancelLock.current = true;
    setBusy(true);
    setError(null);
    try {
      setOrder(await orderApi.cancel(id));
    } catch (cancelError) {
      setError(cancelError);
    } finally {
      cancelLock.current = false;
      setBusy(false);
    }
  }

  return (
    <>
      <Link to="/orders">← All orders</Link>
      <section className="intro">
        <div>
          <h1>Order #{id}</h1>
          {order && <p>{formatDateTime(order.createdAt)}</p>}
        </div>
        {order && <StatusBadge status={order.status} />}
      </section>
      <ErrorMessage error={error} />
      {location.state?.placed && order?.status === ORDER_STATUS.PLACED && (
        <div className="notice success" role="status">
          {order.payment?.status === 'SUCCESS'
            ? 'Payment successful.'
            : 'Order placed successfully.'}{' '}
          Order ID: {order.id}
        </div>
      )}
      {loading ? (
        <Loading />
      ) : order ? (
        <div className="cart-layout">
          <section className="panel">
            <h2>Order items</h2>
            {order.items.map((item) => (
              <article className="cart-item order-item" key={item.bookId}>
                <div>
                  <h3>{item.title}</h3>
                  <p className="muted">
                    {formatCurrency(item.unitPrice)} × {item.quantity}
                  </p>
                </div>
                <strong>{formatCurrency(item.subtotal)}</strong>
              </article>
            ))}
          </section>
          <aside className="panel summary">
            <h2>Order summary</h2>
            <PaymentDetails payment={order.payment} />
            <div className="summary-line total">
              <span>Total</span>
              <strong>{formatCurrency(order.totalAmount)}</strong>
            </div>
            {order.status === ORDER_STATUS.PLACED && (
              <button className="danger" disabled={busy} onClick={cancel}>
                {busy ? 'Cancelling…' : 'Cancel order'}
              </button>
            )}
            {order.status === ORDER_STATUS.CANCELLED && (
              <p className="muted">This order has been cancelled.</p>
            )}
          </aside>
        </div>
      ) : null}
    </>
  );
}
