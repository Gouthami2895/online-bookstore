# Online Bookstore — React frontend

A small React SPA for the existing **bookstore-backend-standard-login** Spring Boot project (Java 17, Spring Security session authentication, H2).

## 1. Run locally

You need Node.js 20.19+ (20.x) or 22.12+ and npm. Node 22 LTS is recommended.

1. Run the latest Spring Boot backend on port 8080. In its directory:

   ```powershell
   .\mvnw.cmd spring-boot:run
   ```

   Alternatively, run the backend main class in IntelliJ or use `mvn spring-boot:run`.

2. Unzip this frontend project next to the backend. Open the **bookstore-frontend** directory in VS Code/IntelliJ. Open a terminal there:

   ```bash
   npm ci
   npm run dev
   ```

3. Open **http://localhost:5173**. You should see the eight seeded books. Register a user, sign in, then add books to the cart.

If the backend runs at another port, copy `.env.example` to `.env`, edit `BACKEND_URL`, and restart Vite. Use localhost consistently (do not switch between localhost and 127.0.0.1). If another process uses port 5173, stop it or change the port in vite.config.js.

## 2. Why this approach?

| Decision | Reason |
|---|---|
| React + Vite | Straightforward SPA and fast local builds, without adding SSR or a separate frontend server framework. |
| JavaScript | Fits the small scope and avoids a TypeScript migration or extra type definitions under the time constraint. |
| React Router | Browser navigation, deep links, refresh and back/forward work naturally; private routes redirect unauthenticated users to sign-in. |
| useState + useEffect | Only the logged-in user is shared by a few views; component-local state and props are sufficient. Redux and a global store would add complexity here. |
| Browser Fetch API | Already provides HTTP methods, headers, cookie handling and cancellation; Axios is unnecessary for these endpoints. |
| One API module | All paths, request bodies, CSRF and HTTP error handling are centralized instead of repeated in each page. |
| Plain CSS | Small responsive layout; no UI framework/theme setup needed. |
| Vite proxy | Browser talks to a relative /api path on the same origin; Vite forwards API requests to port 8080. No backend CORS changes are required locally. |
| Spring session + CSRF | Reuses the existing built-in authentication filter and server-managed session; no custom JWT or client token storage. |
| Server-owned cart and totals | Refresh after modifications. Backend remains authoritative for totals, stock, ownership and order state. |

No Redux, Axios, Docker, Kubernetes, payment gateway, microservices, external database or cloud resources are needed for this local demonstration.

## 3. Project layout

```text
bookstore-frontend/
  src/
    api/bookstore.js       Fetch wrapper and all backend API functions
    components/common.jsx Shared feedback and money/date formatting
    pages/
      Catalog.jsx          Public book catalog and local search
      AuthPage.jsx         Register and sign in forms
      Cart.jsx             Update quantity, remove, clear, place order
      Orders.jsx           Order list, details, cancellation
    App.jsx                User state, routes, header and route guard
    main.jsx               React application entry point
    styles.css             Responsive styles
  tests/bookstore.test.js   API contract tests with mocked fetch
  vite.config.js            Development and preview API proxy
  package.json
  package-lock.json
```

## 4. Authentication flow

- GET /api/auth/me on startup. A 401 normally means the visitor is not signed in. The public catalog remains accessible.
- For **each** state-changing request (POST, PUT, PATCH, DELETE), the API module gets /api/auth/csrf and uses the returned headerName and token. This includes register and login.
- Register sends JSON (name, email, password) and returns 201 with no body.
- Login sends URL-encoded email and password, not JSON. Spring Security's built-in filter returns 200 with no body and handles its session cookie. The frontend calls /api/auth/me to obtain the current user's email.
- Cookies are included with requests; the browser stores the session cookie, not React or localStorage.
- The first write after login or logout obtains a fresh CSRF token automatically. Spring rotates or removes the old token on those transitions.
- Protected GETs need authentication, **not** a CSRF header.
- The React route guard improves UX, but it is NOT a security boundary. Spring Security validates the session; the backend restricts cart/order access to the authenticated user.
- On a protected API 401, the UI clears user state and navigates to login. Other errors are shown without automatically retrying writes.

**Trade-off:** Fetching the CSRF token before every write adds one network request. For this low-volume demo it removes token caching, synchronization and login/logout refresh complexity. A larger app could cache the token in memory and handle rotation carefully.

## 5. Backend API contract

| HTTP | URL | Body |
|---|---|---|
| GET | /api/books | None |
| GET | /api/auth/csrf | None |
| POST | /api/auth/register | JSON: name, email, password |
| POST | /api/auth/login | Form URL encoded: email, password |
| GET | /api/auth/me | None |
| POST | /api/auth/logout | None |
| GET | /api/cart | None |
| POST | /api/cart/items | JSON: bookId, quantity |
| PUT | /api/cart/items/{bookId} | JSON: quantity |
| DELETE | /api/cart/items/{bookId} | None |
| DELETE | /api/cart | None |
| POST | /api/orders | None |
| GET | /api/orders | None |
| GET | /api/orders/{id} | None |
| PATCH | /api/orders/{id}/cancel | None |

The server handles stock checks, order creation, transactions, and ownership. The UI permits cancellation for PLACED and CONFIRMED, matching the backend. Prices are formatted in INR (local demo assumption; there is no currency field in the backend).

## 6. Quick manual verification

1. Open / without signing in. Verify books appear and title/author search works.
2. Try Add to cart while signed out. Verify login prompt.
3. Register with a unique email and 8+ character password. Sign in. Verify wrong credentials show the backend error.
4. Add a book; open Cart; increment/decrement its quantity and check subtotal and total. Remove or clear items.
5. Add a book, select Place order, verify the order detail, then return to Orders.
6. Cancel the order and confirm CANCELLED. Browse the same book to check restored stock.
7. Refresh a protected page while signed in and verify the session is recognized.
8. Sign out, then open /cart directly. Verify the app redirects to login. Check Network in DevTools: login form body, CSRF header on writes, and cookie-backed GET requests.
9. Restart Spring Boot: H2 is in-memory in the supplied backend, so accounts/orders/stock reset. Register again.

## 7. Build and tests

```bash
npm test
npm run build
npm run preview
```

The tests use Node's built-in test runner and mocked Fetch to verify request methods, paths, cookies, JSON/form bodies, CSRF handling and errors. No extra testing libraries are needed. The production bundle builds to dist/. vite preview runs a local preview at http://localhost:4173 with the same proxy; it is not a production server.

For a future real deployment, serve the built SPA and API behind the same HTTPS origin (or configure precise credentialed CORS if separate), configure history fallback for frontend routes, and use production persistence. This is a local assignment, not a production deployment design.

**Validation in the generation environment:** npm install, all seven API contract tests, and npm run build succeeded. Run the manual flow against your actual backend locally; mocked tests are not end-to-end integration tests.
