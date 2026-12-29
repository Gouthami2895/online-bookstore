# Online Bookstore

A web application for exploring books, managing a cart and placing and tracking orders.

## Technology stack

- Java 17, Spring Boot, Spring Data JPA and H2
- React 19, JavaScript and Vite

## Main features

- Book catalogue search and pagination
- Account registration and session-based sign-in
- Cart quantity management and checkout
- Paginated order history and cancellation

## Prerequisites

- JDK 17 or later
- Node.js 20.19+ (20.x) or 22.12+ and npm
- Internet access for first-time dependency downloads

## Start the backend

Open a terminal in `backend/`.

Windows PowerShell:

```powershell
.\mvnw.cmd spring-boot:run
```

macOS/Linux:

```bash
sh mvnw spring-boot:run
```

## Install and start the frontend

Open a second terminal in `frontend/`.

Windows PowerShell:

```powershell
npm.cmd ci
npm.cmd run dev
```

macOS/Linux:

```bash
npm ci
npm run dev
```

Open the application at **http://localhost:5173**.

## Tests

Run backend tests from `backend/`:

```powershell
.\mvnw.cmd clean test
```

```bash
sh mvnw clean test
```

Run frontend tests from `frontend/`:

```powershell
npm.cmd test
```

```bash
npm test
```

## Simulated checkout

In the cart, choose **Proceed to payment**. Review the items and total, select Credit Card, Debit Card or UPI, and enter the test values below. Choose **Pay Now** once the fields are valid. The order detail page shows the order ID and transaction ID. The receipt remains available under **Orders**.

Use only dummy values. Never enter real payment details.

- For either card, try `Demo User`, `4111111111111111`, a future expiry in `MM/YY` and `123` for the masked CVV. The form requires a nonblank name, 16 card digits, the current month or later and three CVV digits.
- For UPI, try `demo@upi`. The form checks the `name@provider` format and never asks for a PIN or OTP.

Retrying an unresolved payment uses the original method and request without asking for test inputs again.

The authenticated client sends `POST /api/orders` with the session CSRF token, an `Idempotency-Key` and JSON `{"cartVersion":"<version from GET /api/cart>","paymentMethod":"UPI"}`. Retry with the same key, version and method to get the original order. Changing either field under the same key returns HTTP 409. Review and confirm the refreshed cart before starting a new attempt with a new key. See the [backend API examples](backend/README.md#api-notes) for the nested payment response.

Spring injects the payment strategies into `PaymentService`, which looks them up by method. Each strategy shares the same simulated success behavior. Adding a method requires an enum value and a strategy component, with no changes to `OrderService`.

Inventory deduction, order, payment, retry record and cart clearing share one local transaction. A failure rolls back all of them. Cancellation restores stock and keeps the original SUCCESS payment as history.

## Limitations

Payments are simulated. There is no gateway, real charge or refund processing. Dummy inputs stay in the form until submission, method change or leaving the page. They are never transmitted or saved to browser storage or H2. Restarting the backend clears the in-memory H2 database.

## More information

- [Frontend README](frontend/README.md)
- [Backend README](backend/README.md)
