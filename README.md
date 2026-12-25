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

## Limitations

- The database is in-memory H2; data resets when the backend restarts.
- Checkout is a demo flow and does not process payments.

## More information

- [Frontend README](frontend/README.md)
- [Backend README](backend/README.md)
