import { useEffect, useRef, useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { orderApi } from '../api/orderApi.js';
import { HTTP_STATUS } from '../constants/httpStatus.js';
import useCart from './useCart.js';
import { PAYMENT_METHODS } from '../constants/paymentMethods.js';
import useCheckoutState from './useCheckoutState.js';

function canRetry(error) {
  return (
    !error.status ||
    [
      HTTP_STATUS.UNAUTHORIZED,
      HTTP_STATUS.FORBIDDEN,
      HTTP_STATUS.REQUEST_TIMEOUT,
      HTTP_STATUS.TOO_EARLY,
      HTTP_STATUS.TOO_MANY_REQUESTS,
    ].includes(error.status) ||
    error.status >= 500
  );
}

export default function useCheckout(email) {
  const cartState = useCart(email);
  const {
    cart,
    initialLoading: cartLoading,
    stale: cartStale,
    busy: cartBusy,
    refresh: refreshCart,
    setStale: setCartStale,
  } = cartState;
  const { attempt, confirmation, setAttempt, setConfirmation, busy, setBusy, setLastOrderId } =
    useCheckoutState(email);
  const reviewedVersion = useLocation().state?.reviewedVersion;
  const mounted = useRef(false);
  useEffect(() => {
    mounted.current = true;
    return () => {
      mounted.current = false;
    };
  }, []);
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState(null);
  const checkoutLock = useRef(false);
  const refreshLock = useRef(false);
  const navigate = useNavigate();

  const restoredConflict = Boolean(
    attempt?.conflict && cart && !cartLoading && !cartStale && !refreshing,
  );
  const visibleAttempt = restoredConflict ? null : attempt;
  const conflictMessage = attempt?.conflictMessage || 'Checkout needs an updated cart summary.';
  const requiresConfirmation = Boolean(
    restoredConflict ||
    (confirmation?.requiredVersion
      ? confirmation.confirmedVersion !== cart?.cartVersion
      : reviewedVersion && reviewedVersion !== cart?.cartVersion),
  );

  async function refreshConflictSummary(conflictedAttempt) {
    if (refreshLock.current) return;
    refreshLock.current = true;
    setRefreshing(true);
    setCartStale(true);

    try {
      const { applied, cart: refreshedCart } = await refreshCart();
      if (!applied) throw new Error('A newer cart refresh is still in progress.');

      setAttempt(null);
      setConfirmation({ requiredVersion: refreshedCart.cartVersion, confirmedVersion: null });
      setError({
        message: `${conflictedAttempt.conflictMessage || 'Checkout found a cart conflict.'} The updated cart summary is shown below. Confirm it before starting a new checkout attempt.`,
      });
    } catch (refreshError) {
      setError(
        new Error(
          `${conflictedAttempt.conflictMessage || 'Checkout found a cart conflict.'} Cart refresh failed: ${refreshError.message}`,
        ),
      );
    } finally {
      refreshLock.current = false;
      setRefreshing(false);
    }
  }

  async function retryCartRefresh() {
    if (attempt?.conflict) return refreshConflictSummary(attempt);
    if (refreshLock.current) return;
    refreshLock.current = true;
    setRefreshing(true);

    try {
      const { applied } = await refreshCart();
      if (!applied) throw new Error('A newer cart refresh is still in progress.');
      setError(null);
    } catch (refreshError) {
      setError(refreshError);
    } finally {
      refreshLock.current = false;
      setRefreshing(false);
    }
  }

  async function checkout(paymentMethod) {
    if (
      busy ||
      attempt?.invalid ||
      checkoutLock.current ||
      refreshLock.current ||
      cartBusy ||
      cartLoading ||
      refreshing ||
      (cartStale && !attempt)
    ) {
      return;
    }
    if (attempt?.conflict) return;
    if (
      !attempt &&
      (!Object.hasOwn(PAYMENT_METHODS, paymentMethod) ||
        !cart?.cartVersion ||
        !cart.items.length ||
        requiresConfirmation)
    ) {
      return;
    }

    checkoutLock.current = true;
    setBusy(true);
    setError(null);
    let currentAttempt = attempt;

    if (!currentAttempt) {
      currentAttempt = {
        key: crypto.randomUUID(),
        body: { cartVersion: cart.cartVersion, paymentMethod },
      };
      if (!setAttempt(currentAttempt)) {
        setError(new Error('Could not save checkout retry details. Checkout was not started.'));
        checkoutLock.current = false;
        setBusy(false);
        return;
      }
    }

    try {
      const result = await orderApi.place(currentAttempt);
      if (!result?.id) throw new Error('Missing order confirmation. Retry to check the result.');
      setAttempt(null);
      setConfirmation(null);
      setLastOrderId(result.id);
      if (mounted.current)
        navigate(`/orders/${result.id}`, { replace: true, state: { placed: true } });
    } catch (checkoutError) {
      if (checkoutError.status === HTTP_STATUS.CONFLICT) {
        const conflictedAttempt = {
          ...currentAttempt,
          conflict: true,
          conflictMessage: checkoutError.message,
        };
        setAttempt(conflictedAttempt);
        setCartStale(true);
        await refreshConflictSummary(conflictedAttempt);
      } else {
        if (!canRetry(checkoutError)) {
          setAttempt(null);
        }
        setError(checkoutError);
      }
    } finally {
      checkoutLock.current = false;
      setBusy(false);
    }
  }

  function confirmSummary() {
    if (restoredConflict) {
      setAttempt(null);
    }
    setConfirmation({ requiredVersion: cart.cartVersion, confirmedVersion: cart.cartVersion });
    setError(null);
  }

  return {
    cartState,
    proceed: () => navigate('/payment', { state: { reviewedVersion: cart?.cartVersion } }),
    discardAttempt: () => setAttempt(null),
    attempt: visibleAttempt,
    busy,
    refreshing,
    error:
      error ||
      (restoredConflict
        ? {
            message: `${conflictMessage} The cart has been refreshed. Confirm the current summary before placing a new order.`,
          }
        : null),
    requiresConfirmation,
    checkout,
    retryCartRefresh,
    confirmSummary,
  };
}
