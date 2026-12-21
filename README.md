# Online Bookstore

A web application for browsing books, registering and signing in, managing a shopping cart, placing orders, viewing order history and cancelling orders.

## Prerequisites

- Java 17 or later
- Node.js 20.19+ (20.x) or 22.12+ and npm
- Internet access for downloading dependencies on the first run

The backend uses Spring Boot and an embedded H2 database. The frontend uses React and Vite. No external database or Maven installation is required when using the included Maven wrapper.

## Run locally

Extract the ZIP and open the `online-bookstore` folder.

### 1. Start the backend

Open a terminal in `backend/`.

Windows (PowerShell):

```powershell
.\mvnw.cmd spring-boot:run
```

macOS/Linux:

```bash
sh mvnw spring-boot:run
```

The backend runs at http://localhost:8080.

### 2. Start the frontend

Open a second terminal in `frontend/`.

```bash
npm ci
npm run dev
```

### 3. Open the application

Visit http://localhost:5173. Browse the preloaded books, register an account, sign in, add books to the cart and place an order.

The H2 database is in memory. Users, orders and inventory changes reset when the backend restarts.

## Additional instructions

- [Backend setup and tests](backend/README.md)
- [Frontend setup and tests](frontend/README.md)
