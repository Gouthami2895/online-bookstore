import { useContext } from 'react';
import { CheckoutContext } from '../context/checkoutContext.js';

export default function useCheckoutState(email) {
  const context = useContext(CheckoutContext);
  if (!context) {
    throw new Error('useCheckoutState must be used inside CheckoutProvider.');
  }

  const entry = email ? context.getEntry(email) : {};
  return {
    attempt: entry.attempt || null,
    confirmation: entry.confirmation || null,
    setAttempt: (attempt) => context.updateEntry(email, 'attempt', attempt),
    setConfirmation: (confirmation) => context.updateEntry(email, 'confirmation', confirmation),
  };
}
