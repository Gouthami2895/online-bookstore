import { useState } from 'react';
import { CheckoutContext } from './checkoutContext.js';

function storageKey(email, kind) {
  if (kind === 'attempt') return `bookstore.checkout.${encodeURIComponent(email)}`;
  return `bookstore.checkout.${kind}.${encodeURIComponent(email)}`;
}

function readStored(email, kind) {
  try {
    const value = JSON.parse(sessionStorage.getItem(storageKey(email, kind)) || 'null');
    if (kind === 'attempt' && (!value?.key || !value?.body?.cartVersion)) return null;
    return value;
  } catch {
    return null;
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
    const saved = writeStored(email, field, value);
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
