# Online Bookstore backend

This revised Spring Boot 4 / Java 17 backend uses Spring Security's built-in username/password authentication filter. Registration remains a JSON REST endpoint. The existing catalog, cart, order, stock, error-response and security tests are retained; redundant tests of the removed custom login are deleted.

## Setup

1. Back up or commit the current backend first.
2. Replace the entire `src` folder with this one (do not merely overlay files: `LoginRequest.java` has been deleted).
3. The supplied `pom.xml` and Maven wrapper are preserved from your uploaded backend. Run the existing build:
   ```bash
   mvn clean test
   mvn spring-boot:run
   ```
   On Windows, the supplied wrapper can also be used as `mvnw.cmd clean test` and `mvnw.cmd spring-boot:run`.
4. Import the included `bookstore.postman_collection.json`. Enable the cookie jar and clear old localhost cookies after restarting.

The development H2 configuration is in-memory and resets users, orders and stock on restart. The normal catalog is seeded with eight books and initial stock of 20; tests use a separate H2 configuration. This is not production persistence.

## Authentication changes

- Standard form login handles `POST /api/auth/login`.
- Its username parameter is `email`; password is `password`.
- The success handler returns HTTP 200 instead of a redirect. The failure handler routes authentication failures into the existing JSON error handler (invalid credentials: 401).
- Spring Security uses the application's database-backed UserDetailsService and BCrypt password encoder. Default CSRF protection, session security context persistence, session fixation protection, and token invalidation on login/logout are retained.
- Removed the custom controller login method, login DTO, service login method, explicitly exposed AuthenticationManager, manual security context/session operations and custom CSRF repository wiring.
- Registration still validates input, hashes the password, and saves the user. Logout, CSRF endpoint and current-user endpoint remain available.
- Request caching is disabled because API callers should not be redirected to saved requests.

## React / Postman authentication contract

Use the same API base URL via a Vite development proxy or same-origin deployment. Preserve cookies. If serving the frontend and API on different origins, configure the exact trusted origin and allow credentials; the supplied backend assumes same-origin/proxy use.

1. GET `/api/auth/csrf`; save its returned `token` and `headerName`.
2. For first registration only: POST `/api/auth/register` with `Content-Type: application/json`, the CSRF header and JSON `{"name":"Test User","email":"test@example.com","password":"Password@123"}`. Expected 201.
3. POST `/api/auth/login` with `Content-Type: application/x-www-form-urlencoded`, the current CSRF header and form fields `email` and `password`. Expected 200; Spring manages the session cookie. Do not send a JSON body to login.
4. GET `/api/auth/csrf` again after login, then use the returned token for subsequent POST/PUT/PATCH/DELETE requests. GET endpoints do not require a CSRF header.
5. GET `/api/auth/me` returns the logged-in email. POST `/api/auth/logout` with a valid CSRF header returns 204.

Example React fetch (same-origin API proxy):

```js
const csrf = await fetch('/api/auth/csrf', { credentials: 'include' }).then(r => r.json());

const response = await fetch('/api/auth/login', {
  method: 'POST',
  credentials: 'include',
  headers: {
    'Content-Type': 'application/x-www-form-urlencoded',
    [csrf.headerName]: csrf.token,
  },
  body: new URLSearchParams({ email, password }),
});

if (!response.ok) {
  const error = await response.json();
  throw new Error(error.message);
}

// Login returns no response body. Refresh the token for subsequent write requests.
const nextCsrf = await fetch('/api/auth/csrf', { credentials: 'include' }).then(r => r.json());
```

## API coverage

| Method | Endpoint | Success |
|---|---|---|
| GET | /api/books | 200 |
| GET | /api/auth/csrf | 200 |
| POST | /api/auth/register | 201 |
| POST | /api/auth/login | 200 |
| GET | /api/auth/me | 200 |
| POST | /api/auth/logout | 204 |
| GET | /api/cart | 200 |
| POST | /api/cart/items | 204 |
| PUT | /api/cart/items/{bookId} | 204 |
| DELETE | /api/cart/items/{bookId} | 204 |
| DELETE | /api/cart | 204 |
| POST | /api/orders | 201 |
| GET | /api/orders | 200 |
| GET | /api/orders/{id} | 200 |
| PATCH | /api/orders/{id}/cancel | 200 |

The order and cancel requests take no body. Cart modifications remain JSON requests. All protected endpoints require an authenticated session. Missing/invalid CSRF returns 403, unauthenticated protected GETs return 401, and application/MVC exceptions retain their JSON error format.

## Verification

The source contains 75 JUnit test methods and the collection contains 43 requests. Login tests now exercise the real Spring Security filter, including wrong password, successful authentication, session ID rotation, CSRF refresh and logout. There are no tests of the removed custom login method. Java sources and Postman scripts were syntax-checked; the supplied Maven wrapper could not fetch its distribution in the editing environment. Run the actual Maven test suite and Postman workflow locally before committing. The previous test reports and build output are intentionally not included.
