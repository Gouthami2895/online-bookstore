import { MIN_CART_QUANTITY } from '../../constants/cart.js';

export default function QuantityControl({
  title,
  quantity,
  canIncrease,
  disabled = false,
  onDecrease,
  onIncrease,
  onRemove,
  removeAtOne = false,
}) {
  return (
    <div className="quantity" aria-label={`Quantity for ${title}`}>
      {removeAtOne && quantity === 1 ? (
        <button
          type="button"
          className="text-button icon-button"
          aria-label={`Remove ${title} from cart`}
          title="Remove item"
          disabled={disabled}
          onClick={onRemove}
        >
          <svg viewBox="0 0 24 24" aria-hidden="true">
            <path d="M4 7h16M9 7V4h6v3m3 0-1 13H7L6 7m4 4v5m4-5v5" />
          </svg>
        </button>
      ) : (
        <button
          type="button"
          aria-label={`Decrease ${title}`}
          className="secondary"
          disabled={disabled || (removeAtOne && quantity <= MIN_CART_QUANTITY)}
          onClick={onDecrease}
        >
          −
        </button>
      )}
      <span aria-live="polite">{quantity}</span>
      <button
        type="button"
        aria-label={`Increase ${title}`}
        className={`secondary${canIncrease ? '' : ' at-limit'}`}
        disabled={disabled || !canIncrease}
        onClick={onIncrease}
      >
        +
      </button>
    </div>
  );
}
