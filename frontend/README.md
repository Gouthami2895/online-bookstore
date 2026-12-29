# Online Bookstore Frontend

React 19 and JavaScript application built with Vite. Jest, React Testing Library and jsdom run the frontend tests; ESLint and Prettier check code quality and formatting.

## Prerequisites

- Node.js 20.19+ or 22.12+ and npm
- The Spring Boot backend at `http://localhost:8080` for live use

## Install and start

Run from `frontend/`:

```bash
npm ci
npm run dev
```

Windows PowerShell:

```powershell
npm.cmd ci
npm.cmd run dev
```

Open `http://localhost:5173`. Vite proxies `/api` to `http://localhost:8080` for development and preview. Set `BACKEND_URL` in `.env` to use a different backend address.

## Tests and code checks

Run all API contract and React Testing Library tests with one command:

```bash
npm test
```

Windows PowerShell: `npm.cmd test`.

```bash
npm run lint
npm run format:check
```

Use `npm run lint:fix` to apply safe ESLint fixes and `npm run format` to format the frontend. In Windows PowerShell, prefix these commands with `npm.cmd`.

## Production build

```bash
npm run build
npm run preview
```

Windows PowerShell: `npm.cmd run build` and `npm.cmd run preview`. The production files are written to `dist/`; preview uses the same `/api` proxy.

## Structure

- `api/` contains the shared HTTP/CSRF client and feature API modules.
- `context/` and `hooks/` manage authentication, catalogue, cart, checkout and orders.
- `components/` contains shared controls, layout and protected-route handling.
- `pages/` contains auth, catalogue, cart, payment and order screens.
- `constants/`, `utils/` and `styles/` contain shared values, formatters and focused CSS.

## Simulated checkout

In the cart, choose **Proceed to payment**. Review the items and total, select Credit Card, Debit Card or UPI, and enter the test values below. Choose **Pay Now** once the fields are valid. The order detail page shows the order ID and transaction ID. The receipt remains available under **Orders**.

Use only dummy values. Never enter real payment details.

- For either card, try `Demo User`, `4111111111111111`, a future expiry in `MM/YY` and `123` for the masked CVV. The form requires a nonblank name, 16 card digits, the current month or later and three CVV digits.
- For UPI, try `demo@upi`. The form checks the `name@provider` format and never asks for a PIN or OTP.

Retrying an unresolved payment uses the original method and request without asking for test inputs again.

Opening the protected `/payment` page only reads the cart. If its version changed, confirm the updated summary before paying. The available methods map to `CREDIT_CARD`, `DEBIT_CARD` and `UPI`.

The authenticated client sends `POST /api/orders` with the session CSRF token, an `Idempotency-Key` and JSON `{"cartVersion":"<version from GET /api/cart>","paymentMethod":"UPI"}`. Retry with the same key, version and method to get the original order. Changing either field under the same key returns HTTP 409. Review and confirm the refreshed cart before starting a new attempt with a new key.

The browser keeps unresolved requests in session storage by account. **Resume payment** and **Retry checkout** reuse the saved request even if the cart is now empty. If an older request lacks a method, check order history before discarding it.

The UI reads `id` and the nested `payment` fields (`transactionId`, `method`, `status`, `amount`, `paidAt`) from the [order response](../backend/README.md#api-notes).

Spring injects the payment strategies into `PaymentService`, which looks them up by method. Each strategy shares the same simulated success behavior. Adding a method requires an enum value and a strategy component, with no changes to `OrderService`.

Inventory deduction, order, payment, retry record and cart clearing share one local transaction. A failure rolls back all of them. Cancellation restores stock and keeps the original SUCCESS payment as history.

Payments are simulated. There is no gateway, real charge or refund processing. Dummy inputs stay in the form until submission, method change or leaving the page. They are never transmitted or saved to browser storage or H2. Restarting the backend clears the in-memory H2 database.
