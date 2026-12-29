import { useContext } from 'react';
import { CheckoutContext } from '../context/checkoutContext.js';

export default function useCheckoutState(email) {
  const context = useContext(CheckoutContext);
  if (!context) {
    throw new Error('useCheckoutState must be used inside CheckoutProvider.');
  }

  const entry = email ? context.getEntry(email) : {};
  return {
    lastOrderId: entry.lastOrderId,
    setLastOrderId: (id) => context.updateEntry(email, 'lastOrderId', id),
    busy: Boolean(entry.busy),
    setBusy: (busy) => context.updateEntry(email, 'busy', busy),
    attempt: entry.attempt || null,
    confirmation: entry.confirmation || null,
    setAttempt: (attempt) => context.updateEntry(email, 'attempt', attempt),
    setConfirmation: (confirmation) => context.updateEntry(email, 'confirmation', confirmation),
  };
}
