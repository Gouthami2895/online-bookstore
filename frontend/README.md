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
- `pages/` contains auth, catalogue, cart and order screens.
- `constants/`, `utils/` and `styles/` contain shared values, formatters and focused CSS.
