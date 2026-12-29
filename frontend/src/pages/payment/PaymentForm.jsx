import { useState } from 'react';

function validExpiry(value) {
  if (!/^(0[1-9]|1[0-2])\/\d{2}$/.test(value)) return false;
  const [month, year] = value.split('/').map(Number);
  // A card remains valid through the last day of its expiry month.
  return new Date(2000 + year, month, 1) > new Date();
}

const cardFields = [
  {
    id: 'holder',
    label: 'Cardholder name',
    example: 'Demo User',
    valid: (value) => value.trim().length > 0,
    error: 'Enter a test cardholder name.',
  },
  {
    id: 'number',
    label: 'Card number',
    example: '4111111111111111',
    inputMode: 'numeric',
    valid: (value) => /^\d{16}$/.test(value),
    error: 'Enter exactly 16 digits.',
  },
  {
    id: 'expiry',
    label: 'Expiry date (MM/YY)',
    example: '12/' + String(new Date().getFullYear() + 3).slice(-2),
    valid: validExpiry,
    error: 'Enter the current month or a future month in MM/YY format.',
  },
  {
    id: 'cvv',
    label: 'CVV',
    example: '123',
    type: 'password',
    inputMode: 'numeric',
    valid: (value) => /^\d{3}$/.test(value),
    error: 'Enter exactly 3 digits.',
  },
];

const upiFields = [
  {
    id: 'upi',
    label: 'UPI ID',
    example: 'demo@upi',
    valid: (value) => /^[a-z0-9][a-z0-9._-]*@[a-z][a-z0-9]*$/i.test(value),
    error: 'Use a test ID like demo@upi.',
  },
];

export default function PaymentForm({ method, retry, busy, disabled, onPay }) {
  const [values, setValues] = useState({});
  const [touched, setTouched] = useState({});
  const fields = !method || retry ? [] : method === 'UPI' ? upiFields : cardFields;
  const ready =
    method && !disabled && !busy && fields.every((field) => field.valid(values[field.id] || ''));

  function submit(event) {
    event.preventDefault();
    if (!ready) return;
    setValues({});
    setTouched({});
    onPay(method);
  }

  return (
    <form className="form" autoComplete="off" onSubmit={submit}>
      {fields.length > 0 && (
        <p className="muted">
          Test only. Use the examples below. Never enter real payment details.
        </p>
      )}
      {fields.map(({ id, label, example, type, inputMode, valid, error }) => {
        const value = values[id] || '';
        const invalid = touched[id] && !valid(value);
        return (
          <div key={id}>
            <label htmlFor={id}>{label}</label>
            <input
              id={id}
              type={type || 'text'}
              inputMode={inputMode}
              required
              autoComplete="off"
              spellCheck={false}
              placeholder={example}
              value={value}
              aria-invalid={Boolean(invalid)}
              aria-describedby={invalid ? id + '-error' : undefined}
              onChange={(event) => setValues({ ...values, [id]: event.target.value })}
              onBlur={() => setTouched({ ...touched, [id]: true })}
            />
            {invalid && (
              <small id={id + '-error'} className="payment-error" role="alert">
                {error}
              </small>
            )}
          </div>
        );
      })}
      <button type="submit" disabled={!ready}>
        {busy ? 'Processing...' : retry ? 'Retry checkout' : 'Pay Now'}
      </button>
    </form>
  );
}
