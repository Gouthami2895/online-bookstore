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

{"cartVersion":"<value returned by GET /api/cart>"}
```

Use one 1 to 128 character key per checkout attempt and reuse that key and version on network retries. A replay returns the original order without another deduction and leaves any newer cart untouched. Reusing the key with a different version, or confirming a cart whose prices/quantities changed, returns `409 Conflict`; refresh the cart and request confirmation before starting a new attempt with a new key.
- Registration and login use the existing `/api/auth` endpoints and session authentication. Authenticated state-changing requests require the session CSRF token.
- Email uniqueness is enforced by the database; simultaneous duplicate registrations return HTTP 409.
- Payment processing and payment providers are outside the assessment scope.
