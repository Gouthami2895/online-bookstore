# Online Bookstore - Frontend

## Prerequisites

- Node.js 20.19+ (20.x) or 22.12+ and npm
- Running backend at http://localhost:8080 (see [backend README](../backend/README.md))

## Install and start

Open a terminal in this `frontend/` directory.

```bash
npm ci
npm run dev
```

Open http://localhost:5173 in your browser.

If the backend uses a different address, copy `.env.example` to `.env`, update `BACKEND_URL`, and restart Vite. No environment file is needed for the default setup.

## Run tests

```bash
npm test
```

## Build the frontend

```bash
npm run build
```

The generated files are placed in `dist/`. To preview the build locally, keep the backend running and execute `npm run preview`, then open http://localhost:4173.
