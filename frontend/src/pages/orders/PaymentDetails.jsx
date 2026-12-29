import { PAYMENT_METHODS } from '../../constants/paymentMethods.js';
import { formatCurrency } from '../../utils/currency.js';
import { formatDateTime } from '../../utils/date.js';

export default function PaymentDetails({ payment }) {
  if (!payment) return <p className="muted">Payment details unavailable.</p>;
  const { transactionId, method, status, amount, paidAt } = payment;
  return (
    <div className="payment-details">
      <p>Transaction ID: {transactionId || 'Unavailable'}</p>
      <p>Payment method: {PAYMENT_METHODS[method] || 'Unavailable'}</p>
      <p>Payment status: {status || 'Unavailable'}</p>
      <p>Amount paid: {amount == null ? 'Unavailable' : formatCurrency(amount)}</p>
      <p>Paid at: {paidAt ? formatDateTime(paidAt) : 'Unavailable'}</p>
    </div>
  );
}
