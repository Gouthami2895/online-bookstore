# Online Bookstore Backend

Spring Boot REST API on Java 17 with Spring Data JPA and an embedded H2 database. It provides a book catalogue, session-authenticated cart and order APIs, registration/login, validation, and structured errors. The H2 console is disabled. H2 data resets when the application restarts.

## Prerequisites and setup

- JDK 17 or later
- Internet access for the Maven wrapper's first dependency download

Run from this `backend/` directory:

```powershell
.\mvnw.cmd spring-boot:run
```

```bash
sh mvnw spring-boot:run
```

The API starts at `http://localhost:8080`; the public catalogue is `GET /api/books`.

## Tests

```powershell
.\mvnw.cmd clean test
```

```bash
sh mvnw clean test
```

## API notes

- `GET /api/books?search=java&page=0&size=10` searches book titles and authors case-insensitively, then paginates. `search` is optional. Pages default to 20 items, cap at 100, and sort by title then ID. Book sort fields are `id`, `title`, `author`, `price`, and `stockQuantity`.
- `GET /api/orders?page=0&size=10` returns only the signed-in user's orders. It uses the same page defaults and sorts newest first, then by ID. Order sort fields are `id`, `createdAt`, `status`, and `totalAmount`. Both endpoints return `content`, `number`, `size`, `totalElements`, `totalPages`, `first`, `last`, and `empty`. Negative page numbers, non-positive sizes, and unsupported sort fields return HTTP 400.
- `GET /api/cart` returns each item's current `price`, `stockQuantity`, `quantity`, and `subtotal`, plus `totalQuantity`, `totalPrice`, and an opaque `cartVersion`.
- Cart stock checks are advisory: add/update do not reserve or deduct inventory. Users may have the same book in their carts. Reducing an existing quantity remains allowed if available stock has fallen below that quantity. Checkout authoritatively checks and atomically deducts stock.
- Checkout uses current server-side prices and snapshots them in order items. Send the cart version displayed to the customer:

```http
POST /api/orders
Idempotency-Key: 6a4f8b43-5a9b-4b82-813a-dbc4e27574d6
Content-Type: application/json
X-CSRF-TOKEN: <session CSRF token>

{"cartVersion":"<value returned by GET /api/cart>","paymentMethod":"UPI"}
```

Only the frontend validates the dummy card fields or UPI ID. The request contains just the cart version and method. The required method is `CREDIT_CARD`, `DEBIT_CARD` or `UPI`. Missing or invalid values return HTTP 400.

Use one 1 to 128 character key per checkout attempt and reuse that key, version and method on network retries. A replay returns the original order without another deduction and leaves any newer cart untouched. Reusing the key with a different version or method, or confirming a cart whose prices/quantities changed, returns `409 Conflict`; refresh the cart and request confirmation before starting a new attempt with a new key.
- Registration and login use the existing `/api/auth` endpoints and session authentication. Authenticated state-changing requests require the session CSRF token.
- Email uniqueness is enforced by the database; simultaneous duplicate registrations return HTTP 409.

The server calculates the total. Checkout, order history entries, details and cancellation include the same payment fields. Example response excerpt

```json
{
  "id": 1024,
  "status": "PLACED",
  "totalAmount": 1200.00,
  "payment": {
    "transactionId": "1783f645-9f31-4b8d-bacd-7226bbb46f13",
    "method": "UPI",
    "status": "SUCCESS",
    "amount": 1200.00,
    "paidAt": "2026-12-29T10:00:00Z"
  }
}
```

## Payment design

Spring injects the payment strategies into `PaymentService`, which looks them up by method. Each strategy shares the same simulated success behavior. Adding a method requires an enum value and a strategy component, with no changes to `OrderService`.

Inventory deduction, order, payment, retry record and cart clearing share one local transaction. A failure rolls back all of them. Cancellation restores stock and keeps the original SUCCESS payment as history.

Payments are simulated. There is no gateway, real charge or refund processing. Dummy inputs stay in the form until submission, method change or leaving the page. They are never transmitted or saved to browser storage or H2. Restarting the backend clears the in-memory H2 database.
