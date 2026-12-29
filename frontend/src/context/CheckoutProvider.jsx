import { useState } from 'react';
import { PAYMENT_METHODS } from '../constants/paymentMethods.js';
import { CheckoutContext } from './checkoutContext.js';

function storageKey(email, kind) {
  if (kind === 'attempt') return `bookstore.checkout.${encodeURIComponent(email)}`;
  return `bookstore.checkout.${kind}.${encodeURIComponent(email)}`;
}

function readStored(email, kind) {
  try {
    const value = JSON.parse(sessionStorage.getItem(storageKey(email, kind)) || 'null');
    if (kind !== 'attempt' || !value) return value;
    const { key, body, conflict, conflictMessage } = value;
    if (
      typeof key !== 'string' ||
      !/^[!-~]+$/.test(key) ||
      key.length > 128 ||
      typeof body?.cartVersion !== 'string' ||
      !body.cartVersion.trim() ||
      typeof body.paymentMethod !== 'string' ||
      !Object.hasOwn(PAYMENT_METHODS, body.paymentMethod)
    ) {
      return { invalid: true };
    }
    const attempt = {
      key,
      body: { cartVersion: body.cartVersion, paymentMethod: body.paymentMethod },
    };
    if (conflict === true)
      return {
        ...attempt,
        conflict,
        conflictMessage: typeof conflictMessage === 'string' ? conflictMessage : null,
      };
    return attempt;
  } catch {
    return kind === 'attempt' ? { invalid: true } : null;
  }
}

function writeStored(email, kind, value) {
  try {
    const key = storageKey(email, kind);
    if (value) sessionStorage.setItem(key, JSON.stringify(value));
    else sessionStorage.removeItem(key);
    return true;
  } catch {
    return false;
  }
}

export function CheckoutProvider({ children }) {
  const [entries, setEntries] = useState({});

  function getEntry(email) {
    const key = encodeURIComponent(email);
    return (
      entries[key] || {
        attempt: readStored(email, 'attempt'),
        confirmation: readStored(email, 'confirmation'),
      }
    );
  }

  function updateEntry(email, field, value) {
    const persistent = field === 'attempt' || field === 'confirmation';
    const saved = !persistent || writeStored(email, field, value);
    if (!saved && value && field === 'attempt' && !value.conflict) return false;
    const key = encodeURIComponent(email);
    setEntries((current) => ({
      ...current,
      [key]: {
        ...(current[key] || {
          attempt: readStored(email, 'attempt'),
          confirmation: readStored(email, 'confirmation'),
        }),
        [field]: value,
      },
    }));
    return saved;
  }

  return (
    <CheckoutContext.Provider value={{ getEntry, updateEntry }}>
      {children}
    </CheckoutContext.Provider>
  );
}
