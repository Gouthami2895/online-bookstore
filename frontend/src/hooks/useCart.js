import { useCallback, useEffect, useRef, useState } from 'react';
import useCheckoutState from './useCheckoutState.js';
import { cartApi } from '../api/cartApi.js';

export default function useCart(owner) {
  // A checkout can finish after the user navigates back to the cart or catalogue.
  const { lastOrderId } = useCheckoutState(owner);
  const [snapshot, setSnapshot] = useState({ owner: null, cart: null, error: null, stale: false });
  const [busy, setBusy] = useState(false);
  const [pendingBookId, setPendingBookId] = useState(null);
  const readId = useRef(0);
  const mutationLock = useRef(false);
  const enabled = Boolean(owner);
  const initialLoading =
    enabled && (snapshot.owner !== owner || snapshot.lastOrderId !== lastOrderId);
  const cart = initialLoading || !enabled ? null : snapshot.cart;
  const error = snapshot.owner === owner ? snapshot.error : null;
  const stale = enabled && snapshot.owner === owner && snapshot.stale;

  const refresh = useCallback(
    async (signal) => {
      const currentRead = ++readId.current;
      try {
        const freshCart = await cartApi.get(signal);
        const applied = currentRead === readId.current && !signal?.aborted;
        if (applied) {
          setSnapshot({ owner, lastOrderId, cart: freshCart, error: null, stale: false });
        }
        return { cart: freshCart, applied };
      } catch (refreshError) {
        if (currentRead === readId.current && !signal?.aborted) {
          setSnapshot((current) => ({
            owner,
            lastOrderId,
            cart: current.owner === owner ? current.cart : null,
            error: refreshError,
            stale: true,
          }));
        }
        throw refreshError;
      }
    },
    [owner, lastOrderId],
  );

  useEffect(() => {
    if (!enabled) return undefined;

    const controller = new AbortController();
    refresh(controller.signal).catch(() => {});
    return () => {
      controller.abort();
      readId.current += 1;
    };
  }, [enabled, refresh]);

  const mutate = useCallback(
    async (action, bookId = null) => {
      if (!enabled || mutationLock.current) return;
      mutationLock.current = true;
      setBusy(true);
      setPendingBookId(bookId);
      setSnapshot((current) => ({ ...current, error: null }));

      try {
        await action();
        const { applied } = await refresh();
        if (!applied) setSnapshot((current) => ({ ...current, stale: true }));
      } catch (mutationError) {
        try {
          const { applied } = await refresh();
          setSnapshot((current) => ({
            ...current,
            stale: !applied,
            error: mutationError,
          }));
        } catch (refreshError) {
          setSnapshot((current) => ({
            ...current,
            stale: true,
            error: new Error(
              `${mutationError.message} Cart refresh failed: ${refreshError.message}`,
            ),
          }));
        }
      } finally {
        mutationLock.current = false;
        setPendingBookId(null);
        setBusy(false);
      }
    },
    [enabled, refresh],
  );

  function setStale(value) {
    setSnapshot((current) => ({ ...current, stale: value }));
  }

  return {
    cart,
    initialLoading,
    busy,
    pendingBookId,
    stale,
    error,
    refresh,
    addItem: (bookId) => mutate(() => cartApi.addItem(bookId), bookId),
    updateItem: (bookId, quantity) => mutate(() => cartApi.updateItem(bookId, quantity), bookId),
    removeItem: (bookId) => mutate(() => cartApi.removeItem(bookId), bookId),
    clearCart: () => mutate(() => cartApi.clear()),
    setStale,
  };
}
