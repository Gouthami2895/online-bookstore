import { ORDER_STATUS } from '../../constants/orderStatus.js';

export default function StatusBadge({ status }) {
  const cancelled = status === ORDER_STATUS.CANCELLED;
  return <span className={`status${cancelled ? ' cancelled' : ''}`}>{status}</span>;
}
